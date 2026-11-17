package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.exception.MalformedPayloadException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("VatBreakdownLine value object")
class VatBreakdownLineTest {

    private static Amount eur(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    @Test
    @DisplayName("the breakdown line carries its category, its rate and its three amounts")
    void theBreakdownLineCarriesItsCategoryItsRateAndItsThreeAmounts() {
        VatBreakdownLine line = VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), eur("30.00"), eur("6.30"), eur("36.30"));

        assertThat(line.vatType()).isEqualTo(ProductVatType.STANDARD);
        assertThat(line.taxableBase().value()).isEqualByComparingTo("30.00");
        assertThat(line.taxAmount().value()).isEqualByComparingTo("6.30");
        assertThat(line.totalAmount().value()).isEqualByComparingTo("36.30");
    }

    @Test
    @DisplayName("the total of the line must be the base plus the tax")
    void theTotalOfTheLineMustBeTheBasePlusTheTax() {
        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), eur("30.00"), eur("6.30"), eur("40.00")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must equal taxableBase + taxAmount");
    }

    @Test
    @DisplayName("an amount of another currency is rejected")
    void anAmountOfAnotherCurrencyIsRejected() {
        Amount pounds = Amount.create(new BigDecimal("6.30"), Currency.GBP);

        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), eur("30.00"), pounds, eur("36.30")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must use the currency");
    }

    @Test
    @DisplayName("a negative amount is rejected")
    void aNegativeAmountIsRejected() {
        assertThatThrownBy(() -> VatBreakdownLine.create(ProductVatType.STANDARD,
                VatRate.create(new BigDecimal("21.00")), eur("-30.00"), eur("6.30"), eur("-23.70")))
                .isInstanceOf(MalformedPayloadException.class);
    }
}
