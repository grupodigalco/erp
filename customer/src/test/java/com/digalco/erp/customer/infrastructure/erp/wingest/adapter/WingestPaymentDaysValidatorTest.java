package com.digalco.erp.customer.infrastructure.erp.wingest.adapter;

import com.digalco.erp.customer.application.usecase.ErrorSincronizacion;
import com.digalco.erp.customer.domain.entities.Customer;
import com.digalco.erp.customer.infrastructure.erp.wingest.testutil.CustomerMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestPaymentDaysValidator (vendor preflight, Wingest cap 2)")
class WingestPaymentDaysValidatorTest {

    private final WingestPaymentDaysValidator validator = new WingestPaymentDaysValidator();

    @Nested
    @DisplayName("paymentDays within cap (Wingest soporta hasta 2)")
    class HappyPath {

        @Test
        @DisplayName("paymentDays null → empty (happy path, 0 días)")
        void paymentDays_null_returnsEmpty() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withPaymentDays(null)
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("paymentDays de exactamente 2 → empty (happy path, en el límite)")
        void paymentDays_two_returnsEmpty() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withPaymentDays(List.of(15, 30))
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("paymentDays exceeding cap → ValidationError didáctico")
    class OverCap {

        @Test
        @DisplayName("paymentDays de 3 → ValidationError 'Wingest sólo soporta hasta 2...'")
        void paymentDays_three_returnsValidationError() {
            Customer customer = CustomerMother.aValidCustomer()
                    .withPaymentDays(List.of(5, 15, 30))
                    .build();

            Optional<ErrorSincronizacion> result = validator.validate(customer);

            assertThat(result).isPresent();
            assertThat(result.get()).isInstanceOf(ErrorSincronizacion.ValidationError.class);
            assertThat(((ErrorSincronizacion.ValidationError) result.get()).message())
                    .contains("Wingest sólo soporta hasta 2")
                    .contains("cliente tiene 3");
        }
    }
}