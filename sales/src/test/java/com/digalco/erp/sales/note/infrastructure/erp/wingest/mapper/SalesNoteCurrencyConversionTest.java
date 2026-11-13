package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLinePricingMapper;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNoteCurrencyConversion (currency conversion of the note)")
class SalesNoteCurrencyConversionTest {

    @Test
    @DisplayName("a converted amount keeps the physical column scale")
    void a_converted_amount_keeps_the_physical_column_scale() {
        BigDecimal converted = SalesNoteCurrencyConversion.toDocumentCurrency(new BigDecimal("100.000000"),
                new BigDecimal("1.25"), DecimalScales.COLUMN_SCALE);

        assertThat(converted).isEqualByComparingTo("125.000000");
        assertThat(converted.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("the monetary amount of a converted line lands at the money scale")
    void the_monetary_amount_of_a_converted_line_lands_at_the_money_scale() {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.getPricing().setPreven(new BigDecimal("100.000000"));
        entity.getPricing().setSubtot(new BigDecimal("100.000000"));
        entity.getTraceability().setPrediv(new BigDecimal("125.000000"));
        entity.getTraceability().setSubtotdiv(new BigDecimal("125.000000"));

        LineCommercialPricing pricing = SalesNoteLinePricingMapper.toDomainPricing(entity, Currency.USD,
                new BigDecimal("1.25"));

        assertThat(pricing.unitPrice().value()).isEqualByComparingTo("125.00");
        assertThat(pricing.unitPrice().value().scale()).isEqualTo(DecimalScales.MONEY_SCALE);
        assertThat(pricing.lineTotal().value().scale()).isEqualTo(DecimalScales.MONEY_SCALE);
    }

    @Test
    @DisplayName("the round trip through the column scale is not idempotent")
    void the_round_trip_through_the_column_scale_is_not_idempotent() {
        BigDecimal base = new BigDecimal("10.000000");
        BigDecimal document = SalesNoteCurrencyConversion.toDocumentCurrency(base, new BigDecimal("0.12345678"),
                DecimalScales.COLUMN_SCALE);

        BigDecimal backToBase = SalesNoteCurrencyConversion.toBaseCurrency(document, new BigDecimal("0.12345678"),
                DecimalScales.COLUMN_SCALE);

        assertThat(backToBase).isNotEqualByComparingTo(base);
        assertThat(backToBase.scale()).isEqualTo(6);
    }
}
