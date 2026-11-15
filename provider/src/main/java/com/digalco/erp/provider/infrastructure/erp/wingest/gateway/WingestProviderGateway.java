package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.ErpProviderReferenceGateway;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.shared.application.ports.TechnicalError;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.wingest.error.WingestSqlExceptionTranslator;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.adapter", havingValue = "wingest")
public class WingestProviderGateway implements ErpProviderGateway, ErpProviderReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProviderGateway.class);

    private final WingestProviderJpaRepository jpaRepository;

    public WingestProviderGateway(WingestProviderJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByCode(Code code) {
        log.debug("existsByCode code={}", code.value());
        try {
            return jpaRepository.existsById(code.value());
        } catch (DataAccessException ex) {
            throw WingestSqlExceptionTranslator.technicalFailure("provider.existsByCode", ex);
        }
    }

    @Override
    @Transactional
    public Result<Provider, TechnicalError> save(
            Provider provider,
            PaymentMethodProjection paymentMethodProjection,
            PostalCodeProjection postalProjection) {
        try {
            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, paymentMethodProjection.paymentMethodCode(), postalProjection);
            jpaRepository.save(entity);

            Integer codpro = provider.identification().code().value();
            Optional<ProviderEntity> reloaded = jpaRepository.findById(codpro);
            if (reloaded.isEmpty()) {
                return new Result.Error<>(WingestSqlExceptionTranslator.persistenceFailure(
                        "provider.save",
                        "Provider " + codpro + " missing after save (UPSERT should always leave a row)"));
            }
            return new Result.Ok<>(ProviderEntityMapper.toDomain(
                    reloaded.get(), paymentMethodProjection, postalProjection));
        } catch (DataAccessException ex) {
            return new Result.Error<>(WingestSqlExceptionTranslator.handle("provider.save", ex));
        }
    }
}
