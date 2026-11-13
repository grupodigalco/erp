package com.digalco.erp.catalog.infrastructure.erp.wingest.gateway;

import com.digalco.erp.catalog.application.ports.ErpProductReferenceGateway;
import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestProductReferenceGateway implements ErpProductReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProductReferenceGateway.class);

    private final WingestProductJpaRepository jpaRepository;

    public WingestProductReferenceGateway(WingestProductJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsBySku(ProductSku sku) {
        String codart = sku.value().trim();
        log.debug("existsBySku codart={}", codart);
        try {
            return jpaRepository.existsById(codart);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("product.existsBySku", ex);
        }
    }
}
