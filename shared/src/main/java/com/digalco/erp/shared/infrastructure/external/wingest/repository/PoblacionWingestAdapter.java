package com.digalco.erp.shared.infrastructure.external.wingest.repository;

import com.digalco.erp.shared.application.ports.PoblacionRepository;
import com.digalco.erp.shared.application.usecase.ErrorPostalCode;
import com.digalco.erp.shared.domain.valueobjects.Pais;
import com.digalco.erp.shared.domain.valueobjects.Poblacion;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.infrastructure.external.wingest.mapper.PoblacionJpaMapper;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Wingest implementation of the
 * {@link com.digalco.erp.shared.application.ports.PoblacionRepository} port.
 * Composes the three Spring Data methods into the cascading contract; the
 * {@code E}-letter variant lives entirely inside the {@code @Query} of
 * {@link PoblacionJpaRepository} &mdash; this adapter NEVER composes SQL
 * (verified by the {@code adapterNeverComposesSql} reflection test).
 *
 * <h2>Exception translation</h2>
 *
 * {@link DataAccessException} (Spring's translated JPA / JDBC exception
 * hierarchy) maps to {@link ErrorPostalCode.TechnicalError}. Any other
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
public final class PoblacionWingestAdapter implements PoblacionRepository {

    private static final Logger log = LoggerFactory.getLogger(PoblacionWingestAdapter.class);

    private final PoblacionJpaRepository springData;

    public PoblacionWingestAdapter(PoblacionJpaRepository springData) {
        this.springData = springData;
    }

    @Override
    public Result<Optional<Poblacion>, ErrorPostalCode> buscarPorCodigoCompleto(
            Pais pais, PostalCode codigo) {
        try {
            Optional<Poblacion> opt = springData.findByCodpaisAndCodpos(pais.value(), codigo.value())
                    .map(PoblacionJpaMapper::toDomain);
            return new Result.Ok<>(opt);
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at exact lookup (codpais={}, codpos={})",
                    pais.value(), codigo.value(), ex);
            return new Result.Error<>(new ErrorPostalCode.TechnicalError("JDBC exact lookup failed"));
        }
    }

    @Override
    public Result<Optional<Poblacion>, ErrorPostalCode> buscarPorPrefijo(
            Pais pais, String prefijoDosDigitos) {
        try {
            List<com.digalco.erp.shared.infrastructure.external.wingest.entity.PoblacionEntity> rows =
                    springData.findByPaisPrefijo(pais.value(), prefijoDosDigitos);
            if (rows.isEmpty()) {
                return new Result.Ok<>(Optional.<Poblacion>empty());
            }
            // @Query sorts by codpos ASC; pick the first row.
            Poblacion first = PoblacionJpaMapper.toDomain(rows.get(0));
            return new Result.Ok<>(Optional.of(first));
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at prefix lookup (codpais={}, prefijo={})",
                    pais.value(), prefijoDosDigitos, ex);
            return new Result.Error<>(new ErrorPostalCode.TechnicalError("JDBC prefix lookup failed"));
        }
    }

    @Override
    public Result<Optional<Poblacion>, ErrorPostalCode> buscarPorPais(Pais pais) {
        try {
            Optional<Poblacion> opt = springData.findFirstByCodpaisOrderByCodposAsc(pais.value())
                    .map(PoblacionJpaMapper::toDomain);
            return new Result.Ok<>(opt);
        } catch (DataAccessException ex) {
            log.warn("Wingest JDBC failure at country-only lookup (codpais={})", pais.value(), ex);
            return new Result.Error<>(new ErrorPostalCode.TechnicalError("JDBC country lookup failed"));
        }
    }
}
