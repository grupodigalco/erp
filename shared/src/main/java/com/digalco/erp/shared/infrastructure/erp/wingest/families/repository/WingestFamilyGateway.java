package com.digalco.erp.shared.infrastructure.erp.wingest.families.repository;

import com.digalco.erp.shared.application.ports.ErpFamilyGateway;
import com.digalco.erp.shared.application.projection.FamilyProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.entity.FamilyEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.families.mapper.FamilyEntityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public final class WingestFamilyGateway implements ErpFamilyGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestFamilyGateway.class);

    private final FamilyJpaRepository repository;

    public WingestFamilyGateway(FamilyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<FamilyProjection> findByCategoryText(String categoryText) {
        log.debug("Wingest family lookup (desadi={})", categoryText);
        Optional<FamilyEntity> hit = repository.findFirstByDesadiContainingOrderByCodfamAsc(categoryText);
        return hit.map(FamilyEntityMapper::toProjection);
    }
}
