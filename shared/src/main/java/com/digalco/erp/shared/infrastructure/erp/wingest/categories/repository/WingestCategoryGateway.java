package com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.mapper.FamilyEntityMapper;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// Not final: the @Transactional demarcation is applied through a CGLIB proxy,
// which cannot subclass a final class.
@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestCategoryGateway implements ErpCategoryGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCategoryGateway.class);

    private final FamilyJpaRepository repository;

    public WingestCategoryGateway(FamilyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CategoryProjection> findByCategoryText(String categoryText) {
        log.debug("findByCategoryText desadi={}", categoryText);
        try {
            Optional<FamilyEntity> hit = repository.findFirstByDesadiContainingOrderByCodfamAsc(categoryText);
            return hit.map(FamilyEntityMapper::toProjection);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("category.findByCategoryText", ex);
        }
    }
}
