package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VatBreakdownLineTest {

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    @Test
    @DisplayName("create with consistent amounts exposes every component of the line")
    void create_with_consistent_amounts_exposes_every_component() {
        VatBreakdownLine line = VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("121.00", Currency.EUR));

        assertThat(line.vatType()).isEqualTo(ProductVatType.STANDARD);
        assertThat(line.percentage().value()).isEqualByComparingTo("21.00");
        assertThat(line.taxableBase().value()).isEqualByComparingTo("100.00");
        assertThat(line.taxAmount().value()).isEqualByComparingTo("21.00");
        assertThat(line.totalAmount().value()).isEqualByComparingTo("121.00");
    }

    @Test
    @DisplayName("create with amounts in mixed currencies is rejected")
    void create_with_mixed_currencies_is_rejected() {
        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), amount("100.00", Currency.EUR),
                amount("21.00", Currency.USD), amount("121.00", Currency.EUR)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxAmount");
    }

    @Test
    @DisplayName("create with a total amount different from the base plus the tax is rejected")
    void create_with_a_total_amount_different_from_base_plus_tax_is_rejected() {
        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("120.00", Currency.EUR)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("totalAmount")
                .hasMessageContaining("121.00");
    }

    @Test
    @DisplayName("create with no taxable base and no tax amount is rejected")
    void create_with_no_taxable_base_and_no_tax_amount_is_rejected() {
        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), amount("0.00", Currency.EUR),
                amount("0.00", Currency.EUR), amount("0.00", Currency.EUR)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxableBase");
    }

    @Test
    @DisplayName("create with a negative taxable base is rejected")
    void create_with_a_negative_taxable_base_is_rejected() {
        Amount negativeBase = new Amount(new BigDecimal("-1.00"), Currency.EUR);

        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), negativeBase,
                amount("21.00", Currency.EUR), amount("20.00", Currency.EUR)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("create with a null vat type is rejected")
    void create_with_a_null_vat_type_is_rejected() {
        assertThatThrownBy(() -> VatBreakdownLine.create(null,
                VatRate.create(new BigDecimal("21.00")), amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("121.00", Currency.EUR)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("vatType");
    }

    @Test
    @DisplayName("the bypass constructor keeps the raw values untouched")
    void the_bypass_constructor_keeps_the_raw_values_untouched() {
        Amount base = new Amount(new BigDecimal("100.00"), Currency.EUR);

        VatBreakdownLine line = new VatBreakdownLine(ProductVatType.STANDARD, null, base, null, null);

        assertThat(line.vatType()).isEqualTo(ProductVatType.STANDARD);
        assertThat(line.percentage()).isNull();
        assertThat(line.taxableBase()).isSameAs(base);
        assertThat(line.taxAmount()).isNull();
        assertThat(line.totalAmount()).isNull();
    }
}
