package com.digalco.erp.provider.application.mapper;

import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.application.usecase.ErrorSincronizacion;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;

public final class SyncErrorMapper {

    private SyncErrorMapper() {
    }

    public static ErrorSincronizacion fromValidationError(ValidationError error) {
        return new ErrorSincronizacion.ValidationError(error.message());
    }

    public static ErrorSincronizacion fromPaymentMethodError(PaymentMethodError error) {
        return switch (error) {
            case PaymentMethodError.NotFound n -> new ErrorSincronizacion.ValidationError(
                    "ERP Externo no tiene forma de pago '" + n.name() + "'");
            case PaymentMethodError.Validation v -> new ErrorSincronizacion.ValidationError(v.message());
            case PaymentMethodError.Technical t -> new ErrorSincronizacion.TechnicalError(t.message());
        };
    }

    public static ErrorSincronizacion fromPostalCodeError(PostalCodeError error, Country country) {
        return switch (error) {
            case PostalCodeError.NotFound n -> new ErrorSincronizacion.ValidationError(
                    "ERP Externo no tiene códigos postales para el país '"
                            + country.code().value() + "'");
            case PostalCodeError.Validation v -> new ErrorSincronizacion.ValidationError(v.message());
            case PostalCodeError.Technical t -> new ErrorSincronizacion.TechnicalError(t.message());
        };
    }
}
