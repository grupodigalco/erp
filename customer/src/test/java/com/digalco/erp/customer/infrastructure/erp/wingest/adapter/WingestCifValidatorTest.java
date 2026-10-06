package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestCifValidator (vendor preflight, Wingest varchar(20))")
class WingestCifValidatorTest {

    private final WingestCifValidator validator = new WingestCifValidator();

    @Nested
    @DisplayName("vat within cap (ES cif = vat, no prefix)")
    class HappyPath {

        @Test
        @DisplayName("vat ES de 20 chars exactos → no excede el cap (happy path)")
        void vat20Chars_atCap_returnsEmpty() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber("Z".repeat(20))
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("vat exceeding cap → ValidationError didáctico (no se trunca)")
    class OverCap {

        @Test
        @DisplayName("vat ES de 21 chars → ValidationError '...excede los 20 caracteres...'")
        void vat21Chars_overCap_returnsValidationError() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber("X".repeat(21))
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(result.get()).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) result.get()).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
        }

        @Test
        @DisplayName("vat PT de 19 chars → cif compuesto de 21 chars → excede el cap")
        void vatPt19CharComposed_overCap_returnsValidationError() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withFiscalCountryCode("PT")
                    .withVatNumber("Y".repeat(19))
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(result.get()).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) result.get()).message())
                    .contains("tiene 21");
        }

        @Test
        @DisplayName("error message NO contiene el vat crudo (PII / verifactu)")
        void errorMessage_doesNotEchoRawVat() {
            String vat = "ABCD" + "X".repeat(17);
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber(vat)
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(((ErrorSincronizacion.ValidationError) result.get()).message())
                    .doesNotContain(vat)
                    .doesNotContain("ABCD");
        }
    }
}