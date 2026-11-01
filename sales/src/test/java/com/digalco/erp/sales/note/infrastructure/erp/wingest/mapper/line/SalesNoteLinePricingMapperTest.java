package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax.SalesNoteTaxConfigurationMapper;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteLinePricingMapper (line albfacli -> LineTaxInfo)")
class SalesNoteLinePricingMapperTest {

    @Test
    @DisplayName("a NORMAL line rehydrates the rate of the NORMAL tramo of the header")
    void line_with_normal_category_rehydrates_the_rate_of_the_normal_tramo() {
        LineTaxInfo taxInfo = SalesNoteLinePricingMapper.toDomainTaxInfo(
                aLineWithVatCategory(ProductVatType.NORMAL.code()),
                aTaxConfigurationWithNormalRate(new BigDecimal("21.000")));

        assertThat(taxInfo.vatType()).isEqualTo(ProductVatType.NORMAL);
        assertThat(taxInfo.vatRate().value()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("a REDUCED line rehydrates the zero rate when the header has no rate for the REDUCED tramo")
    void line_with_reduced_category_rehydrates_the_zero_rate_without_a_rate_of_the_tramo() {
        LineTaxInfo taxInfo = SalesNoteLinePricingMapper.toDomainTaxInfo(
                aLineWithVatCategory(ProductVatType.REDUCED.code()),
                aTaxConfigurationWithNormalRate(new BigDecimal("21.000")));

        assertThat(taxInfo.vatType()).isEqualTo(ProductVatType.REDUCED);
        assertThat(taxInfo.vatRate().value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("a line without a VAT category rehydrates an absent category and the zero rate")
    void line_without_vat_category_rehydrates_an_absent_category_and_the_zero_rate() {
        LineTaxInfo taxInfo = SalesNoteLinePricingMapper.toDomainTaxInfo(
                aLineWithVatCategory(""),
                aTaxConfigurationWithNormalRate(new BigDecimal("21.000")));

        assertThat(taxInfo.vatType()).isNull();
        assertThat(taxInfo.vatRate().value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("a line rehydrated without a tax configuration rehydrates the zero rate")
    void line_rehydrated_without_a_tax_configuration_rehydrates_the_zero_rate() {
        LineTaxInfo taxInfo = SalesNoteLinePricingMapper.toDomainTaxInfo(
                aLineWithVatCategory(ProductVatType.NORMAL.code()), null);

        assertThat(taxInfo.vatType()).isEqualTo(ProductVatType.NORMAL);
        assertThat(taxInfo.vatRate().value()).isEqualByComparingTo("0.00");
    }

    private static SalesNoteLineEntity aLineWithVatCategory(String vatCategory) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        entity.getPricing().setTipivaart(vatCategory);
        return entity;
    }

    private static TaxConfiguration aTaxConfigurationWithNormalRate(BigDecimal normalRate) {
        SalesNoteEntityTaxConfiguration configuration = new SalesNoteEntityTaxConfiguration();
        configuration.setRegiva("RE");
        configuration.setTpciva1(normalRate);
        return SalesNoteTaxConfigurationMapper.toDomain(configuration, null);
    }
}
