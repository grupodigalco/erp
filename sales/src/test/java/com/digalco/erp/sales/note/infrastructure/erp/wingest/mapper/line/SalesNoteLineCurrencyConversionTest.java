package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteLineCurrencyConversion (the currency conversion of the line of the note)")
class SalesNoteLineCurrencyConversionTest {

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
}
