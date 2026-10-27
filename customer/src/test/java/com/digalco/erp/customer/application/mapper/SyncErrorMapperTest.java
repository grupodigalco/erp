package com.digalco.erp.customer.application.mapper;

import com.digalco.erp.customer.application.ports.ValidationError;
import com.digalco.erp.customer.application.usecase.CustomerSyncError;
import com.digalco.erp.shared.application.usecase.PaymentMethodError;
import com.digalco.erp.shared.application.usecase.PostalCodeError;
import com.digalco.erp.shared.domain.valueobjects.geography.Country;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SyncErrorMapper (cross-module CustomerSyncError translation)")
class SyncErrorMapperTest {

    private static final Country ES = Country.create("ES", "España");
    private static final Country FR = Country.create("FR", "Francia");

    @Nested
    @DisplayName("fromPaymentMethodError (PaymentMethodError → CustomerSyncError)")
    class FromPaymentMethodError {

        @Test
        @DisplayName("NotFound(name) → ValidationError carrying the method name in quotes")
        void notFound_mapsToValidationError_carryingTheName() {
            PaymentMethodError error = new PaymentMethodError.NotFound("METODO INEXISTENTE");

            CustomerSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx), NOT TechnicalError (5xx) — "
                            + "the external ERP simply does not have that payment method, which is a 422 for Datom")
                    .isInstanceOf(CustomerSyncError.ValidationError.class);
            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene forma de pago 'METODO INEXISTENTE'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim (any message from the use case)")
        void validation_mapsToValidationError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Validation("paymentMethod mal formado");

            CustomerSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(CustomerSyncError.ValidationError.class);
            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .as("Validation message from the use case must propagate VERBATIM — "
                            + "the mapper does not own translation rules for use-case validation")
                    .isEqualTo("paymentMethod mal formado");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim (bubbles up without touching the message)")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PaymentMethodError error = new PaymentMethodError.Technical("JDBC pool exhausted");

            CustomerSyncError mapped = SyncErrorMapper.fromPaymentMethodError(error);

            assertThat(mapped).isInstanceOf(CustomerSyncError.TechnicalError.class);
            assertThat(((CustomerSyncError.TechnicalError) mapped).message())
                    .as("Technical must bubble up unchanged so the HTTP layer can surface it to ops/dashboards")
                    .isEqualTo("JDBC pool exhausted");
        }
    }

    @Nested
    @DisplayName("fromValidationError (port-level ValidationError → CustomerSyncError)")
    class FromValidationError {

        @Test
        @DisplayName("Generic(msg) → ValidationError(msg) verbatim (the same message the port emitted)")
        void generic_mapsToValidationError_messageVerbatim() {
            ValidationError portError = new ValidationError.Generic(
                    "El cif del cliente excede los 20 caracteres del ERP Externo (tiene 21). "
                  + "No se puede truncar el identificador fiscal.");

            CustomerSyncError mapped = SyncErrorMapper.fromValidationError(portError);

            assertThat(mapped)
                    .as("port-level ValidationError must surface as CustomerSyncError.ValidationError "
                      + "(4xx). The message is vendor-authored (Wingest) and propagates verbatim — "
                      + "the mapper owns no translation rules for preflight validation.")
                    .isInstanceOf(CustomerSyncError.ValidationError.class);
            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
        }

        @Test
        @DisplayName("the port message is not transformed — it is only wrapped in CustomerSyncError.ValidationError")
        void message_passesThroughUnchanged() {
            String original = "Wingest sólo soporta hasta 2 días de pago (cliente tiene 3)";
            ValidationError portError = new ValidationError.Generic(original);

            CustomerSyncError mapped = SyncErrorMapper.fromValidationError(portError);

            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .as("the mapper must NOT alter the vendor-authored message — "
                      + "ADR-009 §2.4 fixes the template; rewriting it here would break the contract "
                      + "with the operator that triage the 422")
                    .isEqualTo(original);
        }
    }

    @Nested
    @DisplayName("fromPostalCodeError (PostalCodeError, Country → CustomerSyncError)")
    class FromPostalCodeError {

        @Test
        @DisplayName("NotFound() → ValidationError carrying the country code of the argument")
        void notFound_mapsToValidationError_carryingCountryCode() {
            PostalCodeError postalError = new PostalCodeError.NotFound();

            CustomerSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(postalError, FR);

            assertThat(mapped)
                    .as("NotFound must surface as ValidationError (4xx) — same rationale as the PM branch: "
                            + "the external ERP having no postal codes for a country is a 422 for Datom, not a 500")
                    .isInstanceOf(CustomerSyncError.ValidationError.class);
            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .isEqualTo("ERP Externo no tiene códigos postales para el país 'FR'");
        }

        @Test
        @DisplayName("NotFound() for ES uses the ES country code — the country argument is the source")
        void notFound_forEs_carriesEsCountryCode() {
            CustomerSyncError mapped = SyncErrorMapper.fromPostalCodeError(
                    new PostalCodeError.NotFound(), ES);

            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .as("The country code must come from the Country argument, NOT be hardcoded — "
                            + "the mapper has no other source for the country")
                    .contains("'ES'")
                    .doesNotContain("'FR'");
        }

        @Test
        @DisplayName("Validation(msg) → ValidationError(msg) verbatim")
        void validation_mapsToValidationError_messageVerbatim() {
            PostalCodeError error = new PostalCodeError.Validation("postalCode con formato inválido");

            CustomerSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(CustomerSyncError.ValidationError.class);
            assertThat(((CustomerSyncError.ValidationError) mapped).message())
                    .isEqualTo("postalCode con formato inválido");
        }

        @Test
        @DisplayName("Technical(msg) → TechnicalError(msg) verbatim")
        void technical_mapsToTechnicalError_messageVerbatim() {
            PostalCodeError error = new PostalCodeError.Technical("JDBC connection timeout");

            CustomerSyncError mapped =
                    SyncErrorMapper.fromPostalCodeError(error, ES);

            assertThat(mapped).isInstanceOf(CustomerSyncError.TechnicalError.class);
            assertThat(((CustomerSyncError.TechnicalError) mapped).message())
                    .isEqualTo("JDBC connection timeout");
        }
    }
}