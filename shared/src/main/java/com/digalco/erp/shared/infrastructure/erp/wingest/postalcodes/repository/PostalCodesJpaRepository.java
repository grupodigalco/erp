package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository;

import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PostalCodesJpaRepository extends JpaRepository<PostalCodesEntity, String> {

    Optional<PostalCodesEntity> findFirstByCodpaisAndCodposContainingOrderByCodposAsc(
            String codpais, String codpos);

    Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String codpais);
}
