package com.digalco.erp.provider.application.mapper;

import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.application.usecase.ProviderSyncError;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SyncErrorMapper (cross-module ProviderSyncError translation)")
class SyncErrorMapperTest {

    private static final Country ES = Country.create("ES", "España");
    private static final Country FR = Country.create("FR", "Francia");

    @Nested
    @DisplayName("fromValidationError (port-level ValidationError → ProviderSyncError)")
    class FromValidationError {

        @Test
        @DisplayName("propagates the port-level message verbatim into ProviderSyncError.ValidationError")
        void fromValidationError_propagatesMessageVerbatim() {
            String original = "El cif del proveedor excede los 20 caracteres del ERP Externo (tiene 21). "
                    + "No se puede truncar el identificador fiscal.";
            ValidationError portError = new ValidationError.Generic(original);

            ProviderSyncError mapped = SyncErrorMapper.fromValidationError(portError);

            assertThat(mapped)
                    .as("port-level ValidationError must surface as ProviderSyncError.ValidationError "
                            + "(4xx). The message is vendor-authored and propagates verbatim.")
                    .isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) mapped).message())
                    .isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("fromPaymentMethodError (PaymentMethodError → ProviderSyncError)")
    class FromPaymentMethodError {

        @Test
        @DisplayName("NotFound(name) → ValidationError with the method name in quotes")
        void fromPaymentMethodError_notFound_returnsValidationErrorWithName() {
            PaymentMethodError error = new PaymentMethodError.NotFound("METODO INEXISTENTE");

            ProviderSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx), NOT TechnicalError (5xx) — "
                            + "the external ERP simply does not have that payment method, which is a 422 for Datom")
                    .isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim (any message from the use case)")
        void fromPaymentMethodError_validation_propagatesVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Validation("paymentMethod mal formado");

            ProviderSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) mapped).message())
                    .isEqualTo("paymentMethod mal formado");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim (bubbled up without touching the message)")
        void fromPaymentMethodError_technical_propagatesVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Technical("JDBC pool exhausted");

            ProviderSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ProviderSyncError.TechnicalError.class);
            assertThat(((ProviderSyncError.TechnicalError) mapped).message())
                    .isEqualTo("JDBC pool exhausted");
        }
    }

    @Nested
    @DisplayName("fromPostalCodeError (PostalCodeError, Country → ProviderSyncError)")
    class FromPostalCodeError {

        @Test
        @DisplayName("NotFound() → ValidationError with the argument's country code")
        void fromPostalCodeError_notFound_returnsValidationErrorWithCountryCode() {
            PostalCodeError postalError = new PostalCodeError.NotFound();

            ProviderSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(postalError, FR);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx) — same rationale as the PM branch: "
                            + "the external ERP having no postal codes for a country is a 422 for Datom, not a 500")
                    .isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene códigos postales para el país 'FR'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim")
        void fromPostalCodeError_validation_propagatesVerbatim() {
            PostalCodeError error = new PostalCodeError.Validation("postalCode con formato inválido");

            ProviderSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ProviderSyncError.ValidationError.class);
            assertThat(((ProviderSyncError.ValidationError) mapped).message())
                    .isEqualTo("postalCode con formato inválido");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim")
        void fromPostalCodeError_technical_propagatesVerbatim() {
            PostalCodeError error = new PostalCodeError.Technical("JDBC connection timeout");

            ProviderSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ProviderSyncError.TechnicalError.class);
            assertThat(((ProviderSyncError.TechnicalError) mapped).message())
                    .isEqualTo("JDBC connection timeout");
        }
    }
}
