package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.ports.ValidationError;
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
        @DisplayName("ES vat of exactly 20 chars → does not exceed the cap (happy path)")
        void vat20Chars_atCap_returnsEmpty() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber("Z".repeat(20))
                    .build();

            Optional<ValidationError> result = validator.validate(customer);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("vat exceeding cap → didactic ValidationError (not truncated)")
    class OverCap {

        @Test
        @DisplayName("ES vat of 21 chars → ValidationError '...excede los 20 caracteres...'")
        void vat21Chars_overCap_returnsValidationError() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber("X".repeat(21))
                    .build();

            Optional<ValidationError> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(result.get()).isInstanceOf(ValidationError.Generic.class);
            assertThat(((ValidationError.Generic) result.get()).message())
                    .contains("20 caracteres")
                    .contains("tiene 21")
                    .contains("No se puede truncar");
        }

        @Test
        @DisplayName("PT vat of 19 chars → composed cif of 21 chars → exceeds the cap")
        void vatPt19CharComposed_overCap_returnsValidationError() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withFiscalCountryCode("PT")
                    .withVatNumber("Y".repeat(19))
                    .build();

            Optional<ValidationError> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(result.get()).isInstanceOf(ValidationError.Generic.class);
            assertThat(((ValidationError.Generic) result.get()).message())
                    .contains("tiene 21");
        }

        @Test
        @DisplayName("the error message does NOT contain the raw vat (PII / verifactu)")
        void errorMessage_doesNotEchoRawVat() {
            String vat = "ABCD" + "X".repeat(17);
            Customer customer = CustomerMother.aValidCustomer()
                    .withVatNumber(vat)
                    .build();

            Optional<ValidationError> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(((ValidationError.Generic) result.get()).message())
                    .doesNotContain(vat)
                    .doesNotContain("ABCD");
        }
    }
}
