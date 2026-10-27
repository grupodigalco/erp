package com.digalco.erp.provider.application.mapper;

import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.application.usecase.ProviderSyncError;
import com.digalco.erp.shared.application.mapper.SyncErrorMessages;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public final class SyncErrorMapper {

    private SyncErrorMapper() {
    }

    public static ProviderSyncError fromValidationError(ValidationError error) {
        return new ProviderSyncError.ValidationError(error.message());
    }

    public static ProviderSyncError fromPaymentMethodError(PaymentMethodError error) {
        return switch (error) {
            case PaymentMethodError.NotFound n -> new ProviderSyncError.ValidationError(
                    SyncErrorMessages.paymentMethodNotFound(n.name()));
            case PaymentMethodError.Validation v -> new ProviderSyncError.ValidationError(v.message());
            case PaymentMethodError.Technical t -> new ProviderSyncError.TechnicalError(t.message());
        };
    }

    public static ProviderSyncError fromPostalCodeError(PostalCodeError error, Country country) {
        return switch (error) {
            case PostalCodeError.NotFound n -> new ProviderSyncError.ValidationError(
                    SyncErrorMessages.postalCodeNotFound(country));
            case PostalCodeError.Validation v -> new ProviderSyncError.ValidationError(v.message());
            case PostalCodeError.Technical t -> new ProviderSyncError.TechnicalError(t.message());
        };
    }
}
