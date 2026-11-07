package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityAddress;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.PostalCodeProjectionResolver;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.identification.CountryCodeResolver;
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
public class WingestProviderGateway implements ErpProviderGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProviderGateway.class);

    private final PostalCodeProjectionResolver postalCodeProjectionResolver;
    private final WingestProviderJpaRepository jpaRepository;

    public WingestProviderGateway(
            PostalCodeProjectionResolver postalCodeProjectionResolver,
            WingestProviderJpaRepository jpaRepository) {
        this.postalCodeProjectionResolver = postalCodeProjectionResolver;
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Provider> findByCode(Code code) {
        log.debug("findByCode code={}", code.value());
        Optional<ProviderEntity> maybeEntity = jpaRepository.findById(code.value());
        if (maybeEntity.isEmpty()) {
            return Optional.empty();
        }
        ProviderEntity entity = maybeEntity.get();
        PostalCodeProjection projection = resolveProjectionForRead(entity);
        return Optional.of(ProviderEntityMapper.toDomain(entity, null, projection));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByCode(Code code) {
        log.debug("existsByCode code={}", code.value());
        return jpaRepository.existsById(code.value());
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
            ProviderEntity reloaded = jpaRepository.findById(codpro)
                    .orElseThrow(() -> new IllegalStateException(
                            "Provider " + codpro + " missing after save (UPSERT should always leave a row)"));
            return new Result.Ok<>(ProviderEntityMapper.toDomain(reloaded, paymentMethodProjection, postalProjection));
        } catch (DataAccessException ex) {
            return new Result.Error<>(new TechnicalError.PersistenceFailure(
                    ex.getMostSpecificCause().getMessage()));
        }
    }

    private PostalCodeProjection resolveProjectionForRead(ProviderEntity entity) {
        ProviderEntityAddress address = entity.getAddress();
        String postalCode = address != null ? MappingUtils.nz(address.getCodpos()) : "";
        CountryCode countryCode = CountryCodeResolver.resolve(
                entity.getIdentification().getTipivacl2(),
                entity.getIdentification().getCif());
        return postalCodeProjectionResolver.resolve(postalCode, countryCode).orElse(null);
    }
}
