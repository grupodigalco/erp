package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import com.digalco.erp.shared.domain.valueobjects.geography.CountryCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "erp.provider.adapter", havingValue = "wingest")
public class WingestProviderGateway implements ErpProviderGateway {

    private static final Logger log = LoggerFactory.getLogger(WingestProviderGateway.class);

    private final LocatePostalCodeUseCase postalUseCase;
    private final WingestProviderJpaRepository jpaRepository;

    public WingestProviderGateway(
            LocatePostalCodeUseCase postalUseCase,
            WingestProviderJpaRepository jpaRepository) {
        this.postalUseCase = postalUseCase;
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
        return Optional.of(ProviderEntityMapper.toDomain(entity, projection));
    }

    @Override
    @Transactional
    public Result<Provider, TechnicalError> save(
            Provider provider, String forpagCode, PostalCodeProjection postalProjection) {
        try {
            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, forpagCode, postalProjection);
            jpaRepository.save(entity);

            Integer codpro = provider.identification().code().value();
            ProviderEntity reloaded = jpaRepository.findById(codpro)
                    .orElseThrow(() -> new IllegalStateException(
                            "Provider " + codpro + " missing after save (UPSERT should always leave a row)"));
            return new Result.Ok<>(ProviderEntityMapper.toDomain(reloaded, postalProjection));
        } catch (DataAccessException ex) {
            return new Result.Error<>(new TechnicalError.PersistenceFailure(
                    ex.getMostSpecificCause().getMessage()));
        }
    }

    private PostalCodeProjection resolveProjectionForRead(ProviderEntity entity) {
        String codpos = entity.getAddress().getCodpos();
        String countryCode = inferCountryCode(entity);
        if (codpos == null || codpos.isBlank() || countryCode == null || countryCode.isBlank()) {
            return null;
        }
        var country = new Country(new CountryCode(countryCode), null);
        Result<PostalCodeProjection, ?> result = postalUseCase.locate(country, codpos);
        return result instanceof Result.Ok<PostalCodeProjection, ?> ok ? ok.value() : null;
    }

    private String inferCountryCode(ProviderEntity entity) {
        Integer tipivacl2 = entity.getIdentification().getTipivacl2();
        if (tipivacl2 == null || tipivacl2 == 1 || tipivacl2 == 4) {
            return "ES";
        }
        String cif = entity.getIdentification().getCif();
        if (cif == null || cif.length() < 2) {
            return "ES";
        }
        return cif.substring(0, 2);
    }
}
