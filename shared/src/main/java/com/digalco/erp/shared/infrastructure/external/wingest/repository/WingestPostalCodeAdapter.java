package com.digalco.erp.shared.infrastructure.external.wingest.repository;

import com.digalco.erp.shared.application.ports.PostalCodeRepository;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.PostalCodeEntry;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.mapper.PostalCodesEntityMapper;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Wingest implementation of the
 * {@link com.digalco.erp.shared.application.ports.PostalCodeRepository} port.
 * Composes the three Spring Data methods into the cascading contract; the
 * {@code E}-letter variant lives entirely inside the {@code @Query} of
 * {@link PostalCodesJpaRepository} &mdash; this adapter NEVER composes SQL
 * (verified by the {@code adapterNeverComposesSql} reflection test).
 *
 * <h2>Exception translation</h2>
 *
 * {@link DataAccessException} (Spring's translated JPA / JDBC exception
 * hierarchy) maps to {@link PostalCodeError.Technical}. Any other
 * {@code RuntimeException} propagates as-is (unexpected &mdash; framework bug,
 * not a domain outcome).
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
public final class WingestPostalCodeAdapter implements PostalCodeRepository {

    private static final Logger log = LoggerFactory.getLogger(WingestPostalCodeAdapter.class);

    private final PostalCodesJpaRepository springData;

    public WingestPostalCodeAdapter(PostalCodesJpaRepository springData) {
        this.springData = springData;
    }

    @Override
    public Result<Optional<PostalCodeEntry>, PostalCodeError> findByFullCode(
            Country country, PostalCode postalCode) {
        try {
            Optional<PostalCodeEntry> opt = springData.findByCodpaisAndCodpos(country.code(), postalCode.value())
                    .map(PostalCodesEntityMapper::toDomain);
            return new Result.Ok<>(opt);
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at exact lookup (codpais={}, codpos={})",
                    country.code(), postalCode.value(), ex);
            return new Result.Error<>(new PostalCodeError.Technical("JDBC exact lookup failed"));
        }
    }

    @Override
    public Result<Optional<PostalCodeEntry>, PostalCodeError> findByPrefix(
            Country country, String prefixTwoDigits) {
        try {
            List<com.digalco.erp.shared.infrastructure.external.wingest.entity.PostalCodesEntity> rows =
                    springData.findByCountryPrefijo(country.code(), prefixTwoDigits);
            if (rows.isEmpty()) {
                return new Result.Ok<>(Optional.<PostalCodeEntry>empty());
            }
            // @Query sorts by codpos ASC; pick the first row.
            PostalCodeEntry first = PostalCodesEntityMapper.toDomain(rows.get(0));
            return new Result.Ok<>(Optional.of(first));
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at prefix lookup (codpais={}, prefix={})",
                    country.code(), prefixTwoDigits, ex);
            return new Result.Error<>(new PostalCodeError.Technical("JDBC prefix lookup failed"));
        }
    }

    @Override
    public Result<Optional<PostalCodeEntry>, PostalCodeError> findByCountry(Country country) {
        try {
            Optional<PostalCodeEntry> opt = springData.findFirstByCodpaisOrderByCodposAsc(country.code())
                    .map(PostalCodesEntityMapper::toDomain);
            return new Result.Ok<>(opt);
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at country-only lookup (codpais={})", country.code(), ex);
            return new Result.Error<>(new PostalCodeError.Technical("JDBC country lookup failed"));
        }
    }
}
