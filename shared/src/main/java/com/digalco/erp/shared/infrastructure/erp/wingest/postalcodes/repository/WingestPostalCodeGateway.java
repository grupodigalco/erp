package com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.repository;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.infrastructure.erp.wingest.postalcodes.mapper.PostalCodesEntityMapper;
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
public class WingestPostalCodeGateway implements ErpPostalCodeGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestPostalCodeGateway.class);

    private final PostalCodesJpaRepository springData;

    public WingestPostalCodeGateway(PostalCodesJpaRepository springData) {
        this.springData = springData;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PostalCodeProjection> findByCodeContaining(Country country, String postalCode) {
        String codpais = country.code().value();
        log.debug("findByCodeContaining codpais={} postalCode={}", codpais, postalCode);
        try {
            return springData.findFirstByCodpaisAndCodposContainingOrderByCodposAsc(codpais, postalCode)
                    .map(PostalCodesEntityMapper::toProjection);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("postalCode.findByCodeContaining", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PostalCodeProjection> findByCountry(Country country) {
        String codpais = country.code().value();
        log.debug("findByCountry codpais={}", codpais);
        try {
            return springData.findFirstByCodpaisOrderByCodposAsc(codpais)
                    .map(PostalCodesEntityMapper::toProjection);
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("postalCode.findByCountry", ex);
        }
    }
}
