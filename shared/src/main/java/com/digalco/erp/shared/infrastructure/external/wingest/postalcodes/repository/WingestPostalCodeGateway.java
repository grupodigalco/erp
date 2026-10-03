package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.repository;

import com.digalco.erp.shared.application.ports.ErpPostalCodeGateway;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.infrastructure.external.projection.PostalCodeProjection;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity.PostalCodesEntity;
import com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.mapper.PostalCodesEntityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Wingest implementation of the
 * {@link com.digalco.erp.shared.application.ports.ErpPostalCodeGateway}
 * port. Composes the three Spring Data methods into the cascading contract;
 * the {@code E}-letter variant lives entirely inside the {@code @Query} of
 * {@link PostalCodesJpaRepository} &mdash; this adapter NEVER composes SQL
 * (verified by the {@code adapterNeverComposesSql} reflection test).
 *
 * <h2>Exception propagation (post T-C9)</h2>
 *
 * With the reference-data-projection port, framework exceptions from JDBC
 * / JPA propagate as unchecked exceptions to the caller. The HTTP layer's
 * {@code @ExceptionHandler} chain translates {@code DataAccessException}
 * into a 503 response. This is a deliberate change from the previous
 * {@code Result}-wrapped port: the projection is reference data, and the
 * use case has no business-level recovery from a JDBC failure.
 *
 * <h2>Precedence contract</h2>
 *
 * This {@code @Component} ships without {@code @ConditionalOnProperty} in
 * this change. The deferred {@code wingest-postal-codes-adapter} change
 * adds {@code @ConditionalOnProperty(name = "erp.shared.postalCodes.adapter",
 * havingValue = "wingest")} so a future SQLpyme adapter does not co-wire
 * as an ambiguous bean (per ADR-005 §2(c) + design §6.3).
 */
@Component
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
