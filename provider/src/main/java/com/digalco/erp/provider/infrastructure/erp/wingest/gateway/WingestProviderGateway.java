package com.digalco.erp.provider.infrastructure.erp.wingest.gateway;

import com.digalco.erp.provider.application.ports.SyncError;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.mapper.ProviderEntityMapper;
import com.digalco.erp.provider.infrastructure.erp.wingest.repository.WingestProviderJpaRepository;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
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
    private final LocatePaymentMethodUseCase paymentMethodUseCase;
    private final WingestProviderJpaRepository jpaRepository;

    public WingestProviderGateway(
            LocatePostalCodeUseCase postalUseCase,
            LocatePaymentMethodUseCase paymentMethodUseCase,
            WingestProviderJpaRepository jpaRepository) {
        this.postalUseCase = postalUseCase;
        this.paymentMethodUseCase = paymentMethodUseCase;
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
        return Optional.of(ProviderEntityMapper.toDomain(entity, projection, null, null));
    }

    @Override
    @Transactional
    public Result<Provider, SyncError> sync(Provider provider) {
        Optional<SyncError.ValidationError> cifError =
                new WingestProviderCifValidator().validate(provider);
        if (cifError.isPresent()) {
            return new Result.Error<>(cifError.get());
        }

        Optional<SyncError.ValidationError> paymentDaysError =
                new WingestProviderPaymentDaysValidator().validate(provider);
        if (paymentDaysError.isPresent()) {
            return new Result.Error<>(paymentDaysError.get());
        }

        PostalCodeProjection postalProjection;
        if (provider.billingAddress() != null) {
            Result<PostalCodeProjection, ?> postalResult = postalUseCase.locate(
                    provider.billingAddress().country(),
                    provider.billingAddress().postalCode().value());
            if (postalResult instanceof Result.Error<?, ?> err) {
                return new Result.Error<>(new SyncError.ValidationError(
                        "No se pudo resolver el código postal del proveedor: " + err.cause()));
            }
            postalProjection = ((Result.Ok<PostalCodeProjection, ?>) postalResult).value();
        } else {
            postalProjection = null;
        }

        Result<PaymentMethodProjection, ?> paymentResult =
                paymentMethodUseCase.locate(provider.paymentMethod().paymentMethod().value());
        if (paymentResult instanceof Result.Error<?, ?> err) {
            return new Result.Error<>(new SyncError.ValidationError(
                    "No se pudo resolver la forma de pago del proveedor: " + err.cause()));
        }
        PaymentMethodProjection paymentProjection =
                ((Result.Ok<PaymentMethodProjection, ?>) paymentResult).value();

        try {
            ProviderEntity entity = ProviderEntityMapper.toEntity(
                    provider, postalProjection, paymentProjection, provider.commercial().currency());
            jpaRepository.save(entity);

            Integer codpro = provider.identification().code().value();
            ProviderEntity reloaded = jpaRepository.findById(codpro)
                    .orElseThrow(() -> new IllegalStateException(
                            "Provider " + codpro + " missing after save (UPSERT should always leave a row)"));
            return new Result.Ok<>(ProviderEntityMapper.toDomain(
                    reloaded, postalProjection, paymentProjection, provider.commercial().currency()));
        } catch (DataAccessException ex) {
            return new Result.Error<>(new SyncError.TechnicalError(
                    ex.getMostSpecificCause().getMessage()));
        }
    }

    private PostalCodeProjection resolveProjectionForRead(ProviderEntity entity) {
        String codpos = entity.getAddress().getCodpos();
        String countryCode = inferCountryCode(entity);
        if (codpos == null || codpos.isBlank() || countryCode == null || countryCode.isBlank()) {
            return null;
        }
        var country = new com.digalco.erp.shared.domain.valueobjects.geography.Country(
                new com.digalco.erp.shared.domain.valueobjects.geography.CountryCode(countryCode), null);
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
