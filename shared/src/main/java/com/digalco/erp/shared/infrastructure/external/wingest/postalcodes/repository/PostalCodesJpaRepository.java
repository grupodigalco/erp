package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository;

import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostalCodesJpaRepository extends JpaRepository<PostalCodesEntity, String> {

    Optional<PostalCodesEntity> findByCodpaisAndCodpos(String codpais, String codpos);

    @Query("""
            SELECT p FROM PostalCodesEntity p
            WHERE p.codpais = :codpais
              AND (p.codpos LIKE CONCAT(:prefijo, '%')
                   OR p.codpos LIKE CONCAT('E', :prefijo, '%'))
            ORDER BY p.codpos
            """)
    List<PostalCodesEntity> findByCountryPrefijo(@Param("codpais") String codpais,
                                            @Param("prefijo") String prefijo);

    Optional<PostalCodesEntity> findFirstByCodpaisOrderByCodposAsc(String codpais);
}
