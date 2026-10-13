package com.digalco.erp.customer.application.dto;

import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerCommercialDto.toDomain()")
class CustomerCommercialDtoTest {

    private static CustomerCommercialDto baseDto(String currencyCode) {
        return new CustomerCommercialDto(
                BillingType.MONTHLY,
                new BigDecimal("1500.00"),
                "Cliente Final", "Zoca", TransportType.PAID,
                "Servicio Normal",
                currencyCode);
    }

    @Nested
    @DisplayName("currencyCode handling")
    class CurrencyCodeHandling {

        @Test
        @DisplayName("null currencyCode defaults to EUR (Datom-protocol convention)")
        void nullDefaultsToEur() {
            CustomerCommercial c = baseDto(null).toDomain();
            assertThat(c.currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("explicit 'EUR' propagates as Currency.EUR")
        void explicitEur() {
            assertThat(baseDto("EUR").toDomain().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("explicit 'USD' propagates as Currency.USD")
        void explicitUsd() {
            assertThat(baseDto("USD").toDomain().currency()).isEqualTo(Currency.USD);
        }

        @Test
        @DisplayName("explicit 'GBP' propagates as Currency.GBP")
        void explicitGbp() {
            assertThat(baseDto("GBP").toDomain().currency()).isEqualTo(Currency.GBP);
        }

        @Test
        @DisplayName("unknown currencyCode 'JPY' raises InvalidCurrencyException (DomainException → 422, not 500)")
        void unknownRejected() {
            assertThatThrownBy(() -> baseDto("JPY").toDomain())
                    .isInstanceOf(com.digalco.erp.shared.domain.valueobjects.payment.InvalidCurrencyException.class)
                    .hasMessageContaining("JPY");
        }
    }

    @Nested
    @DisplayName("field propagation")
    class FieldPropagation {

        @Test
        @DisplayName("every DTO field is carried into the domain CustomerCommercial")
        void everyFieldCarried() {
            CustomerCommercialDto d = baseDto("USD");
            CustomerCommercial c = d.toDomain();
            assertThat(c.billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(c.transportType()).isEqualTo(TransportType.PAID);
            assertThat(c.currency()).isEqualTo(Currency.USD);
        }
    }
}
