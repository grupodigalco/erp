package com.digalco.erp.shared.infrastructure.erp.wingest.currency;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("CurrencyConversion (the currency conversion of the Wingest notes)")
class CurrencyConversionTest {

    @Test
    @DisplayName("a converted amount keeps the physical column scale")
    void a_converted_amount_keeps_the_physical_column_scale() {
        BigDecimal converted = CurrencyConversion.toDocumentCurrency(new BigDecimal("100.000000"),
                new BigDecimal("1.25"), DecimalScales.COLUMN_SCALE);

        assertThat(converted).isEqualByComparingTo("125.000000");
        assertThat(converted.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("the round trip through the column scale is not idempotent")
    void the_round_trip_through_the_column_scale_is_not_idempotent() {
        BigDecimal base = new BigDecimal("10.000000");
        BigDecimal document = CurrencyConversion.toDocumentCurrency(base, new BigDecimal("0.12345678"),
                DecimalScales.COLUMN_SCALE);

        BigDecimal backToBase = CurrencyConversion.toBaseCurrency(document, new BigDecimal("0.12345678"),
                DecimalScales.COLUMN_SCALE);

        assertThat(backToBase).isNotEqualByComparingTo(base);
        assertThat(backToBase.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("the base amount is the document amount divided by the exchange rate")
    void the_base_amount_is_the_document_amount_divided_by_the_exchange_rate() {
        BigDecimal base = CurrencyConversion.toBaseCurrency(new BigDecimal("125.000000"),
                new BigDecimal("1.25"), DecimalScales.COLUMN_SCALE);

        assertThat(base).isEqualByComparingTo("100.000000");
        assertThat(base.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("an absent exchange rate keeps the amount as it is")
    void an_absent_exchange_rate_keeps_the_amount_as_it_is() {
        BigDecimal base = CurrencyConversion.toBaseCurrency(new BigDecimal("125.000000"), null,
                DecimalScales.COLUMN_SCALE);

        assertThat(base).isEqualByComparingTo("125.000000");
    }
}
