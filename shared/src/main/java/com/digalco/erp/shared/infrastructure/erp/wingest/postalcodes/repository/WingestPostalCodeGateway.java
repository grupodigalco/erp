package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.mapper.PostalCodesEntityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.shared.postalCodes.adapter", havingValue = "wingest")
public final class WingestPostalCodeGateway implements ErpPostalCodeGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPostalCodeGateway.class);

    private final PostalCodesJpaRepository springData;

    public WingestPostalCodeGateway(PostalCodesJpaRepository springData) {
        this.springData = springData;
    }

    @Override
    public Optional<PostalCodeProjection> findByFullCode(Country country, String postalCode) {
        String codpais = country.code().value();
        log.debug("Wingest JDBC exact lookup (codpais={}, codpos={})", codpais, postalCode);
        return springData.findByCodpaisAndCodpos(codpais, postalCode)
                .map(PostalCodesEntityMapper::toProjection);
    }

    @Override
    public Optional<PostalCodeProjection> findByPrefix(Country country, String prefixTwoDigits) {
        String codpais = country.code().value();
        log.debug("Wingest JDBC prefix lookup (codpais={}, prefix={})", codpais, prefixTwoDigits);
        List<PostalCodesEntity> rows = springData.findByCountryPrefijo(codpais, prefixTwoDigits);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        // @Query sorts by codpos ASC; pick the first row.
        return Optional.of(PostalCodesEntityMapper.toProjection(rows.get(0)));
    }

    @Override
    public Optional<PostalCodeProjection> findByCountry(Country country) {
        String codpais = country.code().value();
        log.debug("Wingest JDBC country-only lookup (codpais={})", codpais);
        return springData.findFirstByCodpaisOrderByCodposAsc(codpais)
                .map(PostalCodesEntityMapper::toProjection);
    }
}
