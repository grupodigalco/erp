package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.ExchangeRate;
import com.digalco.erp.shared.domain.valueobjects.money.InvalidExchangeRateException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentCurrencyTest {

    @Test
    @DisplayName("euro returns the euro and the unit exchange rate")
    void euro_returns_the_euro_and_the_unit_exchange_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.euro();

        assertThat(documentCurrency.currency()).isEqualTo(Currency.EUR);
        assertThat(documentCurrency.exchangeRate()).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create with the euro and a null rate returns the euro and the unit exchange rate")
    void create_with_the_euro_and_a_null_rate_returns_the_euro_and_the_unit_exchange_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.create(Currency.EUR, null);

        assertThat(documentCurrency.currency()).isEqualTo(Currency.EUR);
        assertThat(documentCurrency.exchangeRate()).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create with a null currency defaults to the euro and the unit exchange rate")
    void create_with_a_null_currency_defaults_to_the_euro_and_the_unit_exchange_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.create(null, null);

        assertThat(documentCurrency.currency()).isEqualTo(Currency.EUR);
        assertThat(documentCurrency.exchangeRate()).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create with a null currency and a supplied rate ignores the rate because the euro rate is always one")
    void create_with_a_null_currency_and_a_supplied_rate_ignores_the_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.create(null, new BigDecimal("1.25"));

        assertThat(documentCurrency.currency()).isEqualTo(Currency.EUR);
        assertThat(documentCurrency.exchangeRate()).isEqualTo(ExchangeRate.ONE);
    }

    @Test
    @DisplayName("create with the dollar and a rate returns the dollar and that rate")
    void create_with_the_dollar_and_a_rate_returns_the_dollar_and_that_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.create(Currency.USD, new BigDecimal("1.1"));

        assertThat(documentCurrency.currency()).isEqualTo(Currency.USD);
        assertThat(documentCurrency.exchangeRate().rate()).isEqualByComparingTo("1.1");
    }

    @Test
    @DisplayName("create with the pound and a rate returns the pound and that rate")
    void create_with_the_pound_and_a_rate_returns_the_pound_and_that_rate() {
        DocumentCurrency documentCurrency = DocumentCurrency.create(Currency.GBP, new BigDecimal("0.85"));

        assertThat(documentCurrency.currency()).isEqualTo(Currency.GBP);
        assertThat(documentCurrency.exchangeRate().rate()).isEqualByComparingTo("0.85");
    }

    @Test
    @DisplayName("create with the dollar and a null rate is rejected")
    void create_with_the_dollar_and_a_null_rate_is_rejected() {
        assertThatThrownBy(() -> DocumentCurrency.create(Currency.USD, null))
                .isInstanceOf(InvalidExchangeRateException.class);
    }

    @Test
    @DisplayName("create with the dollar and a zero rate is rejected")
    void create_with_the_dollar_and_a_zero_rate_is_rejected() {
        assertThatThrownBy(() -> DocumentCurrency.create(Currency.USD, BigDecimal.ZERO))
                .isInstanceOf(InvalidExchangeRateException.class);
    }

    @Test
    @DisplayName("matches accepts an amount in the document currency")
    void matches_accepts_an_amount_in_the_document_currency() {
        DocumentCurrency documentCurrency = DocumentCurrency.euro();

        assertThat(documentCurrency.matches(Amount.create(new BigDecimal("12.50"), Currency.EUR))).isTrue();
    }

    @Test
    @DisplayName("matches rejects an amount in another currency")
    void matches_rejects_an_amount_in_another_currency() {
        DocumentCurrency documentCurrency = DocumentCurrency.euro();

        assertThat(documentCurrency.matches(Amount.create(new BigDecimal("12.50"), Currency.USD))).isFalse();
    }

    @Test
    @DisplayName("matches rejects a null amount")
    void matches_rejects_a_null_amount() {
        DocumentCurrency documentCurrency = DocumentCurrency.euro();

        assertThat(documentCurrency.matches(null)).isFalse();
    }

    @Test
    @DisplayName("the bypass constructor accepts null components without throwing")
    void the_bypass_constructor_accepts_null_components_without_throwing() {
        DocumentCurrency documentCurrency = new DocumentCurrency(null, null);

        assertThat(documentCurrency.currency()).isNull();
        assertThat(documentCurrency.exchangeRate()).isNull();
    }
}
