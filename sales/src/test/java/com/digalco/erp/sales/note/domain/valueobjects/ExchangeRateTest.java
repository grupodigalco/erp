package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ExchangeRateTest {

    @Test
    @DisplayName("the unit rate holds exactly BigDecimal.ONE")
    void unit_rate_holds_exactly_big_decimal_one() {
        assertThat(ExchangeRate.ONE.rate()).isEqualTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("create with a rate greater than zero keeps its value")
    void create_with_rate_greater_than_zero_keeps_its_value() {
        ExchangeRate rate = ExchangeRate.create(new BigDecimal("1.25"));

        assertThat(rate.rate()).isEqualByComparingTo("1.25");
    }

    @Test
    @DisplayName("create normalises trailing zeros so 1.00 equals the unit rate")
    void create_normalises_trailing_zeros_so_one_hundredth_equals_the_unit_rate() {
        ExchangeRate rate = ExchangeRate.create(new BigDecimal("1.00"));

        assertThat(rate.rate()).isEqualTo(new BigDecimal("1"));
        assertThat(rate).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create normalises trailing zeros of a whole amount")
    void create_normalises_trailing_zeros_of_a_whole_amount() {
        ExchangeRate rate = ExchangeRate.create(new BigDecimal("100.00"));

        assertThat(rate.rate()).isEqualTo(new BigDecimal("100"));
    }

    @Test
    @DisplayName("create with a null rate is rejected")
    void create_with_null_rate_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("exchangeRate");
    }

    @Test
    @DisplayName("create with a zero rate is rejected")
    void create_with_zero_rate_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.create(BigDecimal.ZERO))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("exchangeRate");
    }

    @Test
    @DisplayName("create with a negative rate is rejected")
    void create_with_negative_rate_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.create(new BigDecimal("-1.5")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("exchangeRate");
    }

    @Test
    @DisplayName("forCurrency with the euro returns the unit rate even when the rate is null")
    void for_currency_with_the_euro_returns_the_unit_rate_even_when_the_rate_is_null() {
        ExchangeRate rate = ExchangeRate.forCurrency(Currency.EUR, null);

        assertThat(rate).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("forCurrency with the euro returns the unit rate even when a different rate is supplied")
    void for_currency_with_the_euro_returns_the_unit_rate_even_when_a_different_rate_is_supplied() {
        ExchangeRate rate = ExchangeRate.forCurrency(Currency.EUR, new BigDecimal("1.25"));

        assertThat(rate).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("forCurrency with the dollar returns the supplied rate")
    void for_currency_with_the_dollar_returns_the_supplied_rate() {
        ExchangeRate rate = ExchangeRate.forCurrency(Currency.USD, new BigDecimal("1.1"));

        assertThat(rate.rate()).isEqualByComparingTo("1.1");
    }

    @Test
    @DisplayName("forCurrency with the pound returns the supplied rate")
    void for_currency_with_the_pound_returns_the_supplied_rate() {
        ExchangeRate rate = ExchangeRate.forCurrency(Currency.GBP, new BigDecimal("0.85"));

        assertThat(rate.rate()).isEqualByComparingTo("0.85");
    }

    @Test
    @DisplayName("forCurrency with a non euro currency and a null rate is rejected")
    void for_currency_with_a_non_euro_currency_and_a_null_rate_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.forCurrency(Currency.USD, null))
                .isInstanceOf(InvalidSalesNoteValueException.class);
    }

    @Test
    @DisplayName("forCurrency with a non euro currency and a zero rate is rejected")
    void for_currency_with_a_non_euro_currency_and_a_zero_rate_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.forCurrency(Currency.GBP, BigDecimal.ZERO))
                .isInstanceOf(InvalidSalesNoteValueException.class);
    }

    @Test
    @DisplayName("forCurrency with a null currency is rejected")
    void for_currency_with_a_null_currency_is_rejected() {
        assertThatThrownBy(() -> ExchangeRate.forCurrency(null, new BigDecimal("1.1")))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("currency");
    }

    @Test
    @DisplayName("the bypass constructor accepts a null rate without throwing")
    void the_bypass_constructor_accepts_a_null_rate_without_throwing() {
        ExchangeRate rate = new ExchangeRate(null);

        assertThat(rate.rate()).isNull();
    }
}
