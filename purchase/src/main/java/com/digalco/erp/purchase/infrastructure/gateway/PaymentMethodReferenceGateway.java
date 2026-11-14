package com.digalco.erp.purchase.infrastructure.gateway;

import com.digalco.erp.purchase.application.ports.ErpPurchasePaymentMethodReferenceGateway;
import com.digalco.erp.purchase.application.usecase.PurchaseNotePaymentMethodLookupException;
import com.digalco.erp.purchase.application.usecase.PurchaseNotePaymentMethodNotFoundException;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.usecase.LocatePaymentMethodUseCase;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The payment method reference is resolved through the public application API of the module that
// owns the payment method catalogue, so this adapter never talks to the external ERP and it is
// not bound to the vendor selector: it exists whatever the active adapter is (ADR-048).
@Component
public class PaymentMethodReferenceGateway implements ErpPurchasePaymentMethodReferenceGateway {

    private static final Logger log = LoggerFactory.getLogger(PaymentMethodReferenceGateway.class);

    private final LocatePaymentMethodUseCase locatePaymentMethodUseCase;

    public PaymentMethodReferenceGateway(LocatePaymentMethodUseCase locatePaymentMethodUseCase) {
        this.locatePaymentMethodUseCase = locatePaymentMethodUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentMethodProjection resolve(PaymentMethod paymentMethod) {
        // The payment method is optional in the contract: a note that carries none has nothing to
        // resolve, so the catalogue is not consulted and the persistence layer receives an absent
        // projection.
        if (paymentMethod == null || paymentMethod.paymentMethod() == null) {
            return null;
        }
        String name = paymentMethod.paymentMethod().value();
        log.debug("resolve paymentMethod={}", name);
        Result<PaymentMethodProjection, PaymentMethodError> result = locatePaymentMethodUseCase.locate(name);
        return switch (result) {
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
                    new PurchaseNotePaymentMethodNotFoundException(notFound.name());
            case PaymentMethodError.Validation validation ->
                    new InvalidPurchaseNoteValueException("paymentMethod", name, validation.message());
            case PaymentMethodError.Technical technical ->
                    new PurchaseNotePaymentMethodLookupException(technical.message());
        };
    }
}
