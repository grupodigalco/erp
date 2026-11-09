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
    @DisplayName("create with more than two decimals rounds the value instead of rejecting it")
    void create_with_more_than_two_decimals_rounds_the_value() {
        Amount amount = Amount.create(new BigDecimal("1.234"), Currency.EUR);

        assertThat(amount.value()).isEqualByComparingTo("1.23");
        assertThat(amount.value().scale()).isEqualTo(2);
    }

    @Test
    @DisplayName("create rounds a recurring decimal half up")
    void create_rounds_a_recurring_decimal_half_up() {
        assertThat(Amount.create(new BigDecimal("0.125"), Currency.EUR).value()).isEqualByComparingTo("0.13");
        assertThat(Amount.create(new BigDecimal("2.675"), Currency.EUR).value()).isEqualByComparingTo("2.68");
        assertThat(Amount.create(new BigDecimal("1.005"), Currency.EUR).value()).isEqualByComparingTo("1.01");
    }
}
