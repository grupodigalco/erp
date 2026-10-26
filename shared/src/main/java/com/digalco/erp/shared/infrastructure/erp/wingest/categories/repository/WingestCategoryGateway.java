package com.digalco.erp.shared.infrastructure.erp.wingest.categories.repository;

import com.digalco.erp.shared.application.ports.ErpCategoryGateway;
import com.digalco.erp.shared.application.projection.CategoryProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.categories.mapper.FamilyEntityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public final class WingestCategoryGateway implements ErpCategoryGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestCategoryGateway.class);

    private final FamilyJpaRepository repository;

    public WingestCategoryGateway(FamilyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<CategoryProjection> findByCategoryText(String categoryText) {
        log.debug("Wingest category lookup (desadi={})", categoryText);
        Optional<FamilyEntity> hit = repository.findFirstByDesadiContainingOrderByCodfamAsc(categoryText);
        return hit.map(FamilyEntityMapper::toProjection);
    }
}
