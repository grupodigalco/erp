package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineCommercialPricing value object")
class LineCommercialPricingTest {

    private static Amount eur(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    @Test
    @DisplayName("the line total is the price times the quantity when there is no discount")
    void theLineTotalIsThePriceTimesTheQuantityWhenThereIsNoDiscount() {
        LineCommercialPricing pricing = LineCommercialPricing.create(eur("10.00"), eur("15.00"),
                LineDiscount.none(), Quantity.create(new BigDecimal("2.000")));

        assertThat(pricing.lineTotal().value()).isEqualByComparingTo("30.00");
        assertThat(pricing.unitCost().value()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("the discount is subtracted from the gross amount of the line")
    void theDiscountIsSubtractedFromTheGrossAmountOfTheLine() {
        LineCommercialPricing pricing = LineCommercialPricing.create(eur("10.00"), eur("15.00"),
                LineDiscount.fixedAmount(eur("5.00")), Quantity.create(new BigDecimal("2.000")));

        assertThat(pricing.lineTotal().value()).isEqualByComparingTo("25.00");
    }

    @Test
    @DisplayName("a cost of another currency than the price is rejected")
    void aCostOfAnotherCurrencyThanThePriceIsRejected() {
        Amount pounds = Amount.create(new BigDecimal("10.00"), Currency.GBP);

        assertThatThrownBy(() -> LineCommercialPricing.create(pounds, eur("15.00"), LineDiscount.none(),
                Quantity.create(new BigDecimal("2.000"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must use the same currency");
    }

    @Test
    @DisplayName("a discount that exceeds the gross amount of the line is rejected")
    void aDiscountThatExceedsTheGrossAmountOfTheLineIsRejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(eur("10.00"), eur("15.00"),
                LineDiscount.fixedAmount(eur("40.00")), Quantity.create(new BigDecimal("2.000"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("the discount exceeds the gross amount of the line");
    }

    @Test
    @DisplayName("an absent price is rejected")
    void anAbsentPriceIsRejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(eur("10.00"), null, LineDiscount.none(),
                Quantity.create(new BigDecimal("2.000"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("pricing.unitPrice");
    }
}
