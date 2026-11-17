package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineDiscount value object")
class LineDiscountTest {

    private static Amount eur(String value) {
        return Amount.create(new BigDecimal(value), Currency.EUR);
    }

    @Test
    @DisplayName("a discount without kind discounts nothing")
    void aDiscountWithoutKindDiscountsNothing() {
        assertThat(LineDiscount.none().calculateDiscountAmount(eur("100.00")).value())
                .isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("a cascade discounts the amount that is left after every step")
    void aCascadeDiscountsTheAmountThatIsLeftAfterEveryStep() {
        LineDiscount discount = LineDiscount.percentageCascade(
                List.of(new BigDecimal("10.00"), new BigDecimal("5.00")));

        assertThat(discount.calculateDiscountAmount(eur("100.00")).value()).isEqualByComparingTo("14.50");
        assertThat(discount.expression()).isEqualTo("10%+5%");
    }

    @Test
    @DisplayName("a fixed amount discount discounts exactly that amount")
    void aFixedAmountDiscountDiscountsExactlyThatAmount() {
        LineDiscount discount = LineDiscount.fixedAmount(eur("7.50"));

        assertThat(discount.calculateDiscountAmount(eur("100.00")).value()).isEqualByComparingTo("7.50");
        assertThat(discount.expression()).isEqualTo("7.50 EUR");
    }

    @Test
    @DisplayName("an empty cascade is rejected")
    void anEmptyCascadeIsRejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of()))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("a percentage step above one hundred is rejected")
    void aPercentageStepAboveOneHundredIsRejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of(new BigDecimal("120"))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must be between 0 and 100");
    }

    @Test
    @DisplayName("a fixed amount discount of another currency is rejected")
    void aFixedAmountDiscountOfAnotherCurrencyIsRejected() {
        LineDiscount discount = LineDiscount.fixedAmount(
                Amount.create(new BigDecimal("5.00"), Currency.GBP));

        assertThatThrownBy(() -> discount.calculateDiscountAmount(eur("100.00")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must use the same currency");
    }
}
