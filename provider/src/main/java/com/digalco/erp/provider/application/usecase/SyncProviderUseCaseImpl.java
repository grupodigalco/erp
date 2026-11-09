package com.digalco.erp.provider.application.usecase;

import com.digalco.erp.provider.application.dto.ProviderDto;
import com.digalco.erp.provider.application.mapper.ProviderDtoMapper;
import com.digalco.erp.provider.application.mapper.SyncErrorMapper;
import com.digalco.erp.provider.application.ports.CifValidatorPort;
import com.digalco.erp.provider.application.ports.ErpProviderGateway;
import com.digalco.erp.provider.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.provider.application.ports.TechnicalError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.result.Result;

public class SyncProviderUseCaseImpl implements SyncProviderUseCase {

    private final ErpProviderGateway gateway;
    private final CifValidatorPort cifValidator;
    private final PaymentDaysValidatorPort paymentDaysValidator;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public SyncProviderUseCaseImpl(ErpProviderGateway gateway,
                                   CifValidatorPort cifValidator,
                                   PaymentDaysValidatorPort paymentDaysValidator,
                                   LocatePaymentMethodUseCase locatePaymentMethodUseCase,
                                   LocatePostalCodeUseCase locatePostalCodeUseCase) {
        this.gateway = gateway;
        this.cifValidator = cifValidator;
        this.paymentDaysValidator = paymentDaysValidator;
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
        this.locatePostalCodeUseCase = locatePostalCodeUseCase;
    }

    @Override
    public Result<ProviderDto, ProviderSyncError> execute(ProviderDto dto) {
        final Provider provider;
        try {
            provider = ProviderDtoMapper.toDomain(dto);
        } catch (MalformedPayloadException ex) {
            return new Result.Error<>(new ProviderSyncError.MalformedPayload(ex.getMessage()));
        } catch (DomainException ex) {
            return new Result.Error<>(new ProviderSyncError.ValidationError(ex.getMessage()));
        }

        ProviderSyncError preflightFailure = cifValidator.validate(provider)
                .or(() -> paymentDaysValidator.validate(provider))
                .map(SyncErrorMapper::fromValidationError)
                .orElse(null);
        if (preflightFailure != null) return new Result.Error<>(preflightFailure);

        PaymentMethodProjection paymentMethodProjection;
        switch (resolvePaymentMethod(provider)) {
            case Result.Ok<PaymentMethodProjection, ProviderSyncError> ok -> paymentMethodProjection = ok.value();
            case Result.Error<PaymentMethodProjection, ProviderSyncError> err -> {
                return new Result.Error<>(err.cause());
            }
        }

        PostalCodeProjection postalProjection = null;
        if (provider.billingAddress() != null) {
            switch (resolvePostalCode(provider)) {
                case Result.Ok<PostalCodeProjection, ProviderSyncError> ok -> postalProjection = ok.value();
                case Result.Error<PostalCodeProjection, ProviderSyncError> err -> {
                    return new Result.Error<>(err.cause());
                }
            }
        }

        return switch (gateway.save(provider, paymentMethodProjection, postalProjection)) {
            case Result.Ok<Provider, TechnicalError> ok -> new Result.Ok<>(ProviderDtoMapper.toDto(ok.value()));
            case Result.Error<Provider, TechnicalError> err ->
                    new Result.Error<>(new ProviderSyncError.TechnicalError(err.cause().message()));
        };
    }

    private Result<PaymentMethodProjection, ProviderSyncError> resolvePaymentMethod(Provider provider) {
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(provider.paymentMethod().paymentMethod().value());
        return switch (pmResult) {
            case Result.Ok<PaymentMethodProjection, PaymentMethodError> ok ->
                    new Result.Ok<>(ok.value());
            case Result.Error<PaymentMethodProjection, PaymentMethodError> err ->
                    new Result.Error<>(SyncErrorMapper.fromPaymentMethodError(err.cause()));
        };
    }

    private Result<PostalCodeProjection, ProviderSyncError> resolvePostalCode(Provider provider) {
        Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                provider.billingAddress().country(),
                provider.billingAddress().postalCode().value());
        return switch (pcResult) {
            case Result.Ok<PostalCodeProjection, PostalCodeError> ok -> new Result.Ok<>(ok.value());
            case Result.Error<PostalCodeProjection, PostalCodeError> err -> new Result.Error<>(
                    SyncErrorMapper.fromPostalCodeError(err.cause(), provider.billingAddress().country()));
        };
    }
}
