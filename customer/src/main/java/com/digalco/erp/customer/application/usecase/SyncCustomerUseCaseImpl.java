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

        Optional<ErrorSincronizacion> failure = cifValidator.validate(customer);
        if (failure.isPresent()) return new Result.Error<>(failure.get());

        failure = paymentDaysValidator.validate(customer);
        if (failure.isPresent()) return new Result.Error<>(failure.get());

        Result<String, ErrorSincronizacion> pmResult = resolvePaymentMethod(customer);
        if (pmResult instanceof Result.Error<String, ErrorSincronizacion> e) {
            return new Result.Error<>(e.cause());
        }
        String forpagCode = ((Result.Ok<String, ErrorSincronizacion>) pmResult).value();

        PostalCodeProjection postalProjection = null;
        if (customer.billingAddress() != null) {
            Result<PostalCodeProjection, ErrorSincronizacion> pcResult = resolvePostalCode(customer);
            if (pcResult instanceof Result.Error<PostalCodeProjection, ErrorSincronizacion> e) {
                return new Result.Error<>(e.cause());
            }
            postalProjection = ((Result.Ok<PostalCodeProjection, ErrorSincronizacion>) pcResult).value();
        }

        Result<Customer, TechnicalError> persistResult = gateway.save(customer, forpagCode, postalProjection);
        if (persistResult instanceof Result.Error<Customer, TechnicalError> e) {
            return new Result.Error<>(new ErrorSincronizacion.TechnicalError(e.cause().message()));
        }
        Customer saved = ((Result.Ok<Customer, TechnicalError>) persistResult).value();

        return new Result.Ok<>(CustomerDtoMapper.toDto(saved));
    }

    private Result<String, ErrorSincronizacion> resolvePaymentMethod(Customer customer) {
        Result<PaymentMethodProjection, PaymentMethodError> pmResult =
                locatePaymentMethodUseCase.locate(customer.paymentMethod().paymentMethod().value());
        if (pmResult instanceof Result.Error<PaymentMethodProjection, PaymentMethodError> e) {
            return new Result.Error<>(SyncErrorMapper.fromPaymentMethodError(e.cause()));
        }
        return new Result.Ok<>(
                ((Result.Ok<PaymentMethodProjection, PaymentMethodError>) pmResult).value().forpag());
    }

    private Result<PostalCodeProjection, ErrorSincronizacion> resolvePostalCode(Customer customer) {
        Result<PostalCodeProjection, PostalCodeError> pcResult = locatePostalCodeUseCase.locate(
                customer.billingAddress().country(),
                customer.billingAddress().postalCode().value());
        if (pcResult instanceof Result.Error<PostalCodeProjection, PostalCodeError> e) {
            return new Result.Error<>(
                    SyncErrorMapper.fromPostalCodeError(e.cause(), customer.billingAddress().country()));
        }
        return new Result.Ok<>(
                ((Result.Ok<PostalCodeProjection, PostalCodeError>) pcResult).value());
    }
}