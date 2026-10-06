package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.error;

import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestSyncErrorMapper (cross-module ErrorSincronizacion translation)")
class WingestSyncErrorMapperTest {

    private static final Country ES = Country.create("ES", "España");
    private static final Country FR = Country.create("FR", "Francia");

    @Nested
    @DisplayName("fromPaymentMethodError (PaymentMethodError → ErrorSincronizacion)")
    class FromPaymentMethodError {

        @Test
        @DisplayName("NotFound(name) → ValidationError con el nombre del método entre comillas")
        void notFound_mapsToValidationError_carryingTheName() {
            PaymentMethodError error = new PaymentMethodError.NotFound("METODO INEXISTENTE");

            ErrorSincronizacion mapped = WingestSyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx), NOT TechnicalError (5xx) — "
                            + "Wingest simply does not have that payment method, which is a 422 for Datom")
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim (cualquier mensaje del use case)")
        void validation_mapsToValidationError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Validation("paymentMethod mal formado");

            ErrorSincronizacion mapped = WingestSyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .as("Validation message from the use case must propagate VERBATIM — "
                            + "the adapter does not own translation rules for use-case validation")
                    .isEqualTo("paymentMethod mal formado");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim (bubble sin tocar el mensaje)")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Technical("JDBC pool exhausted");

            ErrorSincronizacion mapped = WingestSyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) mapped).message())
                    .as("Technical must bubble up unchanged so the HTTP layer can surface it to ops/dashboards")
                    .isEqualTo("JDBC pool exhausted");
        }
    }

    @Nested
    @DisplayName("fromPostalCodeError (PostalCodeError, Country → ErrorSincronizacion)")
    class FromPostalCodeError {

        @Test
        @DisplayName("NotFound() → ValidationError con el código del país del argumento")
        void notFound_mapsToValidationError_carryingCountryCode() {
            PostalCodeError postalError = new PostalCodeError.NotFound();

            ErrorSincronizacion mapped =
                    WingestSyncErrorMapper.fromPostalCodeError(postalError, FR);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx) — same rationale as the PM branch: "
                            + "Wingest having no postal codes for a country is a 422 for Datom, not a 500")
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene códigos postales para el país 'FR'");
        }

        @Test
        @DisplayName("NotFound() para ES usa el código del país ES — el argumento country es la fuente")
        void notFound_forEs_carriesEsCountryCode() {
            ErrorSincronizacion mapped = WingestSyncErrorMapper.fromPostalCodeError(
                    new PostalCodeError.NotFound(), ES);

            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .as("The country code must come from the Country argument, NOT be hardcoded — "
                            + "the mapper has no other source for the country")
                    .contains("'ES'")
                    .doesNotContain("'FR'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim")
        void validation_mapsToValidationError_messageVerbatim() {
            PostalCodeError error = new PostalCodeError.Validation("postalCode con formato inválido");

            ErrorSincronizacion mapped =
                    WingestSyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("postalCode con formato inválido");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PostalCodeError error = new PostalCodeError.Technical("JDBC connection timeout");

            ErrorSincronizacion mapped =
                    WingestSyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) mapped).message())
                    .isEqualTo("JDBC connection timeout");
        }
    }
}