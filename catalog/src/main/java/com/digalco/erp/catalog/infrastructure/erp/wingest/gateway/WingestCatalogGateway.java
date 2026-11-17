package com.digalco.erp.catalog.infrastructure.erp.wingest.gateway;

import com.digalco.erp.catalog.application.ports.ErpCatalogGateway;
import com.digalco.erp.catalog.domain.entities.Product;
import com.digalco.erp.catalog.infrastructure.erp.wingest.entity.ProductEntity;
import com.digalco.erp.catalog.infrastructure.erp.wingest.mapper.ProductEntityMapper;
import com.digalco.erp.catalog.infrastructure.erp.wingest.repository.WingestProductJpaRepository;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.usecase.CategoryCodeResolver;
import com.digalco.erp.shared.domain.valueobjects.category.CategoryCode;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestCatalogGateway implements ErpCatalogGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCatalogGateway.class);

    private final CategoryCodeResolver categoryCodeResolver;
    private final WingestProductJpaRepository jpaRepository;

    public WingestCatalogGateway(
            CategoryCodeResolver categoryCodeResolver,
            WingestProductJpaRepository jpaRepository) {
        this.categoryCodeResolver = categoryCodeResolver;
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Result<Product, TechnicalError> syncProduct(Product product) {
        log.debug("syncProduct sku={}", product.sku().value());
        try {
            CategoryCode categoryCode = categoryCodeResolver.resolve(product.category().value());
            ProductEntity entity = ProductEntityMapper.toEntity(product, categoryCode);
            jpaRepository.save(entity);

            String codart = entity.getCodart();
            // The reload uses the key the mapper actually wrote (the char(N)
            // padding is trimmed by the mapper, the @Id cannot carry the
            // trimming converter), never the raw domain value: the two must
            // be the same string or the reload would miss the row.
            Optional<ProductEntity> reloaded = jpaRepository.findById(codart);
            if (reloaded.isEmpty()) {
                return new Result.Error<>(WingestSqlExceptionTranslator.persistenceFailure(
                        "catalog.syncProduct",
                        "Product " + codart + " missing after save (UPSERT should always leave a row)"));
            }
            return new Result.Ok<>(ProductEntityMapper.toDomain(reloaded.get(), product));
        } catch (DataAccessException ex) {
            return new Result.Error<>(WingestSqlExceptionTranslator.handle("catalog.syncProduct", ex));
        }
    }
}
