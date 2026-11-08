package com.digalco.erp.provider.infrastructure.erp.wingest.adapter;

import com.digalco.erp.provider.application.ports.ValidationError;
import com.digalco.erp.provider.domain.entities.Provider;
import com.digalco.erp.provider.infrastructure.erp.wingest.testutil.ProviderMother;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WingestProviderPaymentDaysValidator (vendor preflight, Wingest cap 2)")
class WingestProviderPaymentDaysValidatorTest {

    private final WingestProviderPaymentDaysValidator validator =
            new WingestProviderPaymentDaysValidator();

    @Nested
    @DisplayName("paymentDays within cap (Wingest diapag1 + diapag2 = 2 columns)")
    class HappyPath {

        @Test
        @DisplayName("paymentDays null → empty (happy path, 0 days)")
        void paymentDaysNull_returnsEmpty() {
            Provider provider = ProviderMother.aValidProvider()
                    .withPaymentDays(null)
                    .build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("paymentDays of exactly 2 → empty (happy path, at the limit)")
        void paymentDaysTwo_returnsEmpty() {
            Provider provider = ProviderMother.aValidProvider()
                    .withPaymentDays(List.of(15, 30))
                    .build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("The canonical DE provider carries no payment days → empty")
        void canonicalProviderWithoutPaymentDays_returnsEmpty() {
            Provider provider = ProviderMother.chgMeridianAg().build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("paymentDays exceeding cap → didactical ValidationError")
    class OverCap {

        @Test
        @DisplayName("paymentDays of 3 → ValidationError 'Wingest only supports up to 2...'")
        void paymentDaysThree_returnsValidationError() {
            Provider provider = ProviderMother.aValidProvider()
                    .withPaymentDays(List.of(5, 15, 30))
                    .build();

            Optional<ValidationError> result = validator.validate(provider);

            assertThat(result).isPresent();
            assertThat(result.get().message())
                    .contains("3")
                    .contains("2");
        }
    }
}