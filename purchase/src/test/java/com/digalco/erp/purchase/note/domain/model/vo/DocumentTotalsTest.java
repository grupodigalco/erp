package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DocumentTotals value object")
class DocumentTotalsTest {

    private static Amount eur(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    private static VatBreakdownLine aBreakdownLine() {
        return VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                eur("30.00"), eur("6.30"), eur("36.30"));
    }

    @Test
    @DisplayName("the totals are coherent with their breakdown")
    void theTotalsAreCoherentWithTheirBreakdown() {
        DocumentTotals totals = DocumentTotals.create(eur("30.00"), eur("6.30"), eur("0.00"), eur("36.30"),
                List.of(aBreakdownLine()));

        assertThat(totals.taxableBase().value()).isEqualByComparingTo("30.00");
        assertThat(totals.total().value()).isEqualByComparingTo("36.30");
    }

    @Test
    @DisplayName("the taxable base must be the sum of the bases of the breakdown")
    void theTaxableBaseMustBeTheSumOfTheBasesOfTheBreakdown() {
        assertThatThrownBy(() -> DocumentTotals.create(eur("31.00"), eur("6.30"), eur("0.00"), eur("37.30"),
                List.of(aBreakdownLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("does not match the sum of the breakdown taxable bases");
    }

    @Test
    @DisplayName("the total must be the base plus the tax minus the withholding")
    void theTotalMustBeTheBasePlusTheTaxMinusTheWithholding() {
        assertThatThrownBy(() -> DocumentTotals.create(eur("30.00"), eur("6.30"), eur("0.00"), eur("37.30"),
                List.of(aBreakdownLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must equal taxableBase + taxAmount - withholdingAmount");
    }

    @Test
    @DisplayName("the totals of two documents are compared by value")
    void theTotalsOfTwoDocumentsAreComparedByValue() {
        DocumentTotals totals = DocumentTotals.create(eur("30.00"), eur("6.30"), eur("0.00"), eur("36.30"),
                List.of(aBreakdownLine()));
        DocumentTotals same = DocumentTotals.create(eur("30.00"), eur("6.30"), eur("0.00"), eur("36.30"),
                List.of(aBreakdownLine()));
        DocumentTotals other = DocumentTotals.create(eur("30.00"), eur("7.00"), eur("0.00"), eur("37.00"),
                List.of(VatBreakdownLine.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        eur("30.00"), eur("7.00"), eur("37.00"))));

        assertThat(totals.matches(same)).isTrue();
        assertThat(totals.matches(other)).isFalse();
        assertThat(totals.matches(null)).isFalse();
    }

    @Test
    @DisplayName("an amount of another currency is rejected")
    void anAmountOfAnotherCurrencyIsRejected() {
        Amount pounds = Amount.create(new BigDecimal("6.30"), Currency.GBP);

        assertThatThrownBy(() -> DocumentTotals.create(eur("30.00"), pounds, eur("0.00"), eur("36.30"),
                List.of(aBreakdownLine())))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must use the currency");
    }
}
