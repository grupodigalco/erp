package com.digalco.erp.customer.application.usecase;

import com.digalco.erp.customer.application.dto.CustomerDto;
import com.digalco.erp.customer.application.mapper.CustomerDtoMapper;
import com.digalco.erp.customer.application.mapper.SyncErrorMapper;
import com.digalco.erp.customer.application.ports.CifValidatorPort;
import com.digalco.erp.customer.application.ports.ErpCustomerGateway;
import com.digalco.erp.customer.application.ports.PaymentDaysValidatorPort;
import com.digalco.erp.customer.application.ports.TechnicalError;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.LocatePostalCodeUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.exception.DomainException;
import com.digalco.erp.shared.infrastructure.erp.projection.PaymentMethodProjection;
import com.digalco.erp.shared.infrastructure.erp.projection.PostalCodeProjection;
import com.digalco.erp.shared.result.Result;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SyncCustomerUseCaseImpl implements SyncCustomerUseCase {

    private final ErpCustomerGateway gateway;
    private final CifValidatorPort cifValidator;
    private final PaymentDaysValidatorPort paymentDaysValidator;
    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;
    private final LocatePostalCodeUseCase locatePostalCodeUseCase;

    public SyncCustomerUseCaseImpl(ErpCustomerGateway gateway,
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
    public Result<CustomerDto, ErrorSincronizacion> execute(CustomerDto dto) {
        final Customer customer;
        try {
            customer = CustomerDtoMapper.toDomain(dto);
        } catch (DomainException ex) {
            return new Result.Error<>(new ErrorSincronizacion.ValidationError(ex.getMessage()));
        }

        ErrorSincronizacion preflightFailure = cifValidator.validate(customer)
                .or(() -> paymentDaysValidator.validate(customer))
                .map(SyncErrorMapper::fromValidationError)
                .orElse(null);
        if (preflightFailure != null) return new Result.Error<>(preflightFailure);

        PaymentMethodProjection paymentMethodProjection;
        switch (resolvePaymentMethod(customer)) {
            case Result.Ok<PaymentMethodProjection, ErrorSincronizacion> ok -> paymentMethodProjection = ok.value();
            case Result.Error<PaymentMethodProjection, ErrorSincronizacion> err -> {
                return new Result.Error<>(err.cause());
            }
        }

        PostalCodeProjection postalProjection = null;
        if (customer.billingAddress() != null) {
            switch (resolvePostalCode(customer)) {
                case Result.Ok<PostalCodeProjection, ErrorSincronizacion> ok -> postalProjection = ok.value();
                case Result.Error<PostalCodeProjection, ErrorSincronizacion> err -> {
                    return new Result.Error<>(err.cause());
                }
            }
        }

        return switch (gateway.save(customer, paymentMethodProjection, postalProjection)) {
            case Result.Ok<Customer, TechnicalError> ok -> new Result.Ok<>(CustomerDtoMapper.toDto(ok.value()));
            case Result.Error<Customer, TechnicalError> err ->
                    new Result.Error<>(new ErrorSincronizacion.TechnicalError(err.cause().message()));
        };
    }

    private Result<PaymentMethodProjection, ErrorSincronizacion> resolvePaymentMethod(Customer customer) {
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
        return switch (pmResult) {
            case Result.Ok<PaymentMethodProjection, PaymentMethodError> ok ->
                    new Result.Ok<>(ok.value());
            case Result.Error<PaymentMethodProjection, PaymentMethodError> err ->
                    new Result.Error<>(SyncErrorMapper.fromPaymentMethodError(err.cause()));
        };
    }

    private Result<PostalCodeProjection, ErrorSincronizacion> resolvePostalCode(Customer customer) {
        Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                customer.billingAddress().country(),
                customer.billingAddress().postalCode().value());
        return switch (pcResult) {
            case Result.Ok<PostalCodeProjection, PostalCodeError> ok -> new Result.Ok<>(ok.value());
            case Result.Error<PostalCodeProjection, PostalCodeError> err -> new Result.Error<>(
                    SyncErrorMapper.fromPostalCodeError(err.cause(), customer.billingAddress().country()));
        };
    }
}