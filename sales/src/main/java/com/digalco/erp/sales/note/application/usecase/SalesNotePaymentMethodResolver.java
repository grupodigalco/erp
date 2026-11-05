package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.result.Result;

public final class SalesNotePaymentMethodResolver {

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    public SalesNotePaymentMethodResolver(LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
    }

    // The payment method is optional in the contract: a note that carries none has nothing to
    // resolve, so the catalogue is not consulted and the persistence layer receives an absent
    // projection.
    public PaymentMethodProjection resolve(PaymentMethod paymentMethod) {
        if (paymentMethod == null) {
            return null;
        }
        String name = paymentMethod.paymentMethod().value();
        return switch (locatePaymentMethodUseCase.locate(name)) {
            case Result.Ok<PaymentMethodProjection, PaymentMethodError> ok -> ok.value();
            case Result.Error<PaymentMethodProjection, PaymentMethodError> error ->
                    throw paymentMethodFailure(error.cause(), name);
        };
    }

    // The sealed error of the catalogue decides what the sync reports: an unknown payment method
    // is a rule of the payload, an invalid one is a defect of the payload and a technical one is
    // a defect of the ERP, never of the caller.
    private static RuntimeException paymentMethodFailure(PaymentMethodError error, String name) {
        return switch (error) {
            case PaymentMethodError.NotFound notFound ->
                    new SalesNotePaymentMethodNotFoundException(notFound.name());
            case PaymentMethodError.Validation validation ->
                    new InvalidSalesNoteValueException("paymentMethod", name, validation.message());
            case PaymentMethodError.Technical technical ->
                    new SalesNotePaymentMethodLookupException(technical.message());
        };
    }
}
