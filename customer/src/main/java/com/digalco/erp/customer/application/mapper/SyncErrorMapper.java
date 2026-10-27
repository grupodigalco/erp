package com.digalco.erp.customer.application.mapper;

import com.digalco.erp.customer.application.ports.ValidationError;
import com.digalco.erp.customer.application.usecase.CustomerSyncError;
import com.digalco.erp.shared.application.mapper.SyncErrorMessages;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public final class SyncErrorMapper {

    private SyncErrorMapper() {
    }

    public static CustomerSyncError fromValidationError(ValidationError error) {
        return new CustomerSyncError.ValidationError(error.message());
    }

    public static CustomerSyncError fromPaymentMethodError(PaymentMethodError error) {
        return switch (error) {
            case PaymentMethodError.NotFound n -> new CustomerSyncError.ValidationError(
                    SyncErrorMessages.paymentMethodNotFound(n.name()));
            case PaymentMethodError.Validation v -> new CustomerSyncError.ValidationError(v.message());
            case PaymentMethodError.Technical t -> new CustomerSyncError.TechnicalError(t.message());
        };
    }

    public static CustomerSyncError fromPostalCodeError(PostalCodeError error, Country country) {
        return switch (error) {
            case PostalCodeError.NotFound n -> new CustomerSyncError.ValidationError(
                    SyncErrorMessages.postalCodeNotFound(country));
            case PostalCodeError.Validation v -> new CustomerSyncError.ValidationError(v.message());
            case PostalCodeError.Technical t -> new CustomerSyncError.TechnicalError(t.message());
        };
    }
}