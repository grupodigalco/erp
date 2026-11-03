package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.repository;

import com.digalco.erp.shared.application.ports.ErpPaymentMethodGateway;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.entity.PaymentMethodsEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper.PaymentMethodsEntityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public final class WingestPaymentMethodGateway implements ErpPaymentMethodGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPaymentMethodGateway.class);

    private final PaymentMethodsJpaRepository repository;

    public WingestPaymentMethodGateway(PaymentMethodsJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<PaymentMethodProjection> findByName(String name) {
        log.debug("Wingest JDBC lookup (des={})", name);
        // The catalogue may hold more than one row with the same trimmed description, so the
        // repository returns them all and the gateway keeps the first one, as the original
        // "find first" lookup did.
        List<PaymentMethodsEntity> hits = repository.findAllByTrimmedDesIgnoreCase(name);
        return hits.stream().findFirst().map(PaymentMethodsEntityMapper::toProjection);
    }

    // The catalogue code is the primary key of the row, so the lookup is a plain findById and
    // never a composed query.
    @Override
    public Optional<PaymentMethodProjection> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        log.debug("Wingest JDBC lookup by code (forpag={})", code);
        return repository.findById(code.trim()).map(PaymentMethodsEntityMapper::toProjection);
    }
}