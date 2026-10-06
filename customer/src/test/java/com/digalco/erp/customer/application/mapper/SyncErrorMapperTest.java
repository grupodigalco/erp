package com.digalco.erp.customer.application.mapper;

import com.digalco.erp.customer.application.ports.ValidationError;
import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SyncErrorMapper (cross-module ErrorSincronizacion translation)")
class SyncErrorMapperTest {

    private static final Country ES = Country.create("ES", "España");
    private static final Country FR = Country.create("FR", "Francia");

    @Nested
    @DisplayName("fromPaymentMethodError (PaymentMethodError → ErrorSincronizacion)")
    class FromPaymentMethodError {

        @Test
        @DisplayName("NotFound(name) → ValidationError con el nombre del método entre comillas")
        void notFound_mapsToValidationError_carryingTheName() {
            PaymentMethodError error = new PaymentMethodError.NotFound("METODO INEXISTENTE");

            ErrorSincronizacion mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx), NOT TechnicalError (5xx) — "
                            + "the external ERP simply does not have that payment method, which is a 422 for Datom")
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim (cualquier mensaje del use case)")
        void validation_mapsToValidationError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Validation("paymentMethod mal formado");

            ErrorSincronizacion mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .as("Validation message from the use case must propagate VERBATIM — "
                            + "the mapper does not own translation rules for use-case validation")
                    .isEqualTo("paymentMethod mal formado");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim (bubble sin tocar el mensaje)")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Technical("JDBC pool exhausted");

            ErrorSincronizacion mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) mapped).message())
                    .as("Technical must bubble up unchanged so the HTTP layer can surface it to ops/dashboards")
                    .isEqualTo("JDBC pool exhausted");
        }
    }

    @Nested
    @DisplayName("fromValidationError (port-level ValidationError → ErrorSincronizacion)")
    class FromValidationError {

        @Test
        @DisplayName("Generic(msg) → ValidationError(msg) verbatim (mismo mensaje que el puerto emitió)")
        void generic_mapsToValidationError_messageVerbatim() {
            ValidationError portError = new ValidationError.Generic(
                    "El cif del cliente excede los 20 caracteres del ERP Externo (tiene 21). "
                  + "No se puede truncar el identificador fiscal.");

            ErrorSincronizacion mapped = SyncErrorMapper.fromValidationError(portError);

            assertThat(mapped)
                    .as("port-level ValidationError must surface as ErrorSincronizacion.ValidationError "
                      + "(4xx). The message is vendor-authored (Wingest) and propagates verbatim — "
                      + "the mapper owns no translation rules for preflight validation.")
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
        }

        @Test
        @DisplayName("el mensaje del puerto no se transforma — solo se wrappea en ErrorSincronizacion.ValidationError")
        void message_passesThroughUnchanged() {
            String original = "Wingest sólo soporta hasta 2 días de pago (cliente tiene 3)";
            ValidationError portError = new ValidationError.Generic(original);

            ErrorSincronizacion mapped = SyncErrorMapper.fromValidationError(portError);

            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .as("the mapper must NOT alter the vendor-authored message — "
                      + "ADR-009 §2.4 fixes the template; rewriting it here would break the contract "
                      + "with the operator that triage the 422")
                    .isEqualTo(original);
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
                    SyncErrorMapper.fromPostalCodeError(postalError, FR);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx) — same rationale as the PM branch: "
                            + "the external ERP having no postal codes for a country is a 422 for Datom, not a 500")
                    .isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene códigos postales para el país 'FR'");
        }

        @Test
        @DisplayName("NotFound() para ES usa el código del país ES — el argumento country es la fuente")
        void notFound_forEs_carriesEsCountryCode() {
            ErrorSincronizacion mapped = SyncErrorMapper.fromPostalCodeError(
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
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) mapped).message())
                    .isEqualTo("postalCode con formato inválido");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PostalCodeError error = new PostalCodeError.Technical("JDBC connection timeout");

            ErrorSincronizacion mapped =
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(ErrorSincronizacion.TechnicalError.class);
            assertThat(((ErrorSincronizacion.TechnicalError) mapped).message())
                    .isEqualTo("JDBC connection timeout");
        }
    }
}