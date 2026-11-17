package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DocumentCurrency value object")
class DocumentCurrencyTest {

    @Test
    @DisplayName("the euro document carries the unit exchange rate")
    void theEuroDocumentCarriesTheUnitExchangeRate() {
        DocumentCurrency currency = DocumentCurrency.create(Currency.EUR, null);

        assertThat(currency.currency()).isEqualTo(Currency.EUR);
        assertThat(currency.exchangeRate().rate()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("a foreign document carries the rate it was built with")
    void aForeignDocumentCarriesTheRateItWasBuiltWith() {
        DocumentCurrency currency = DocumentCurrency.create(Currency.GBP, new BigDecimal("1.25"));

        assertThat(currency.exchangeRate().rate()).isEqualByComparingTo("1.25");
    }

    @Test
    @DisplayName("the currency of the document matches only the amounts of that currency")
    void theCurrencyOfTheDocumentMatchesOnlyTheAmountsOfThatCurrency() {
        DocumentCurrency currency = DocumentCurrency.create(Currency.EUR, null);

        assertThat(currency.matches(Amount.create(new BigDecimal("10.00"), Currency.EUR))).isTrue();
        assertThat(currency.matches(Amount.create(new BigDecimal("10.00"), Currency.GBP))).isFalse();
        assertThat(currency.matches(null)).isFalse();
    }
}
