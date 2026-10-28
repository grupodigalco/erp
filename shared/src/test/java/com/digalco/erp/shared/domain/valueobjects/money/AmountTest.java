package com.digalco.erp.shared.domain.valueobjects.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AmountTest {

    @Test
    @DisplayName("create with a positive value returns the value scaled to two decimals")
    void create_with_valid_value_returns_scaled_amount() {
        Amount amount = Amount.create(new BigDecimal("10"), Currency.EUR);

        assertThat(amount.value()).isEqualByComparingTo("10.00");
        assertThat(amount.value().scale()).isEqualTo(2);
        assertThat(amount.currency()).isEqualTo(Currency.EUR);
    }

    @Test
    @DisplayName("create with a null value is rejected")
    void create_with_null_value_is_rejected() {
        assertThatThrownBy(() -> Amount.create(null, Currency.EUR))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessageContaining("value must not be null");
    }

    @Test
    @DisplayName("create with a null currency is rejected")
    void create_with_null_currency_is_rejected() {
        assertThatThrownBy(() -> Amount.create(new BigDecimal("10"), null))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessageContaining("currency must not be null");
    }

    @Test
    @DisplayName("create with a negative value is rejected")
    void create_with_negative_value_is_rejected() {
        assertThatThrownBy(() -> Amount.create(new BigDecimal("-1.00"), Currency.EUR))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("create with more than two decimals is rejected")
    void create_with_more_than_two_decimals_is_rejected() {
        assertThatThrownBy(() -> Amount.create(new BigDecimal("1.234"), Currency.EUR))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessageContaining("more than 2 decimals");
    }
}
