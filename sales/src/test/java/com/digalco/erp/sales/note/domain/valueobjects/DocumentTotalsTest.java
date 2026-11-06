package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentTotalsTest {

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }

    private static VatBreakdownLine normalLine(String base, String tax, String total, Currency currency) {
        return VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                amount(base, currency), amount(tax, currency), amount(total, currency));
    }

    private static VatBreakdownLine reducedLine(String base, String tax, String total, Currency currency) {
        return VatBreakdownLine.create(ProductVatType.REDUCED, VatRate.create(new BigDecimal("10.00")),
                amount(base, currency), amount(tax, currency), amount(total, currency));
    }

    @Test
    @DisplayName("create with a single VAT type exposes every component and keeps the breakdown immutable")
    void create_with_a_single_vat_type_exposes_every_component_and_keeps_the_breakdown_immutable() {
        VatBreakdownLine line = normalLine("100.00", "21.00", "121.00", Currency.EUR);

        DocumentTotals totals = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(line));

        assertThat(totals.taxableBase().value()).isEqualByComparingTo("100.00");
        assertThat(totals.taxAmount().value()).isEqualByComparingTo("21.00");
        assertThat(totals.withholdingAmount().value()).isEqualByComparingTo("0.00");
        assertThat(totals.total().value()).isEqualByComparingTo("121.00");
        assertThat(totals.breakdown()).containsExactly(line);

        assertThatThrownBy(() -> totals.breakdown().add(normalLine("1.00", "0.21", "1.21", Currency.EUR)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("create with several VAT types exposes the whole breakdown")
    void create_with_several_vat_types_exposes_the_whole_breakdown() {
        VatBreakdownLine normal = normalLine("100.00", "21.00", "121.00", Currency.EUR);
        VatBreakdownLine reduced = reducedLine("50.00", "5.00", "55.00", Currency.EUR);

        DocumentTotals totals = DocumentTotals.create(amount("150.00", Currency.EUR),
                amount("26.00", Currency.EUR), amount("0.00", Currency.EUR), amount("176.00", Currency.EUR),
                List.of(normal, reduced));

        assertThat(totals.taxableBase().value()).isEqualByComparingTo("150.00");
        assertThat(totals.taxAmount().value()).isEqualByComparingTo("26.00");
        assertThat(totals.total().value()).isEqualByComparingTo("176.00");
        assertThat(totals.breakdown()).containsExactly(normal, reduced);
    }

    @Test
    @DisplayName("create with a withholding applied keeps the accounting equation")
    void create_with_a_withholding_applied_keeps_the_accounting_equation() {
        DocumentTotals totals = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("15.00", Currency.EUR), amount("106.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR)));

        assertThat(totals.withholdingAmount().value()).isEqualByComparingTo("15.00");
        assertThat(totals.total().value()).isEqualByComparingTo("106.00");
    }

    @Test
    @DisplayName("create without a withholding keeps the accounting equation")
    void create_without_a_withholding_keeps_the_accounting_equation() {
        DocumentTotals totals = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR)));

        assertThat(totals.withholdingAmount().value()).isEqualByComparingTo("0.00");
        assertThat(totals.total().value()).isEqualByComparingTo("121.00");
    }

    @Test
    @DisplayName("create with a breakdown base sum different from the taxable base is rejected")
    void create_with_a_breakdown_base_sum_different_from_the_taxable_base_is_rejected() {
        assertThatThrownBy(() -> DocumentTotals.create(amount("120.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("141.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxableBase");
    }

    @Test
    @DisplayName("create with a breakdown tax sum different from the tax amount is rejected")
    void create_with_a_breakdown_tax_sum_different_from_the_tax_amount_is_rejected() {
        assertThatThrownBy(() -> DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("25.00", Currency.EUR), amount("0.00", Currency.EUR), amount("125.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxAmount");
    }

    @Test
    @DisplayName("create with a total that does not satisfy the accounting equation is rejected")
    void create_with_a_total_that_does_not_satisfy_the_accounting_equation_is_rejected() {
        assertThatThrownBy(() -> DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("122.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("total");
    }

    @Test
    @DisplayName("create with a breakdown line in another currency is rejected")
    void create_with_a_breakdown_line_in_another_currency_is_rejected() {
        assertThatThrownBy(() -> DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.USD))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("currency");
    }

    @Test
    @DisplayName("create with an empty breakdown and a non zero taxable base is rejected")
    void create_with_an_empty_breakdown_and_a_non_zero_taxable_base_is_rejected() {
        assertThatThrownBy(() -> DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("taxableBase");
    }

    @Test
    @DisplayName("matches compares the amounts and the breakdown line by line")
    void matches_compares_the_amounts_and_the_breakdown_line_by_line() {
        DocumentTotals totals = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR)));
        DocumentTotals sameTotals = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR)));
        DocumentTotals otherAmounts = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("15.00", Currency.EUR), amount("106.00", Currency.EUR),
                List.of(normalLine("100.00", "21.00", "121.00", Currency.EUR)));
        DocumentTotals otherLine = DocumentTotals.create(amount("100.00", Currency.EUR),
                amount("21.00", Currency.EUR), amount("0.00", Currency.EUR), amount("121.00", Currency.EUR),
                List.of(reducedLine("100.00", "21.00", "121.00", Currency.EUR)));

        assertThat(totals.matches(sameTotals)).isTrue();
        assertThat(totals.matches(otherAmounts)).isFalse();
        assertThat(totals.matches(otherLine)).isFalse();
        assertThat(totals.matches(null)).isFalse();
    }
}
