package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineDiscount value object")
class LineDiscountTest {

    private static Amount gross() {
        return Amount.create(new BigDecimal("100.00"), Currency.EUR);
    }

    @Test
    @DisplayName("none carries no discount")
    void none_carries_no_discount() {
        LineDiscount discount = LineDiscount.none();

        assertThat(discount.kind()).isEqualTo(LineDiscount.LineDiscountKind.NONE);
        assertThat(discount.percentageSteps()).isEmpty();
        assertThat(discount.fixedAmount()).isNull();
    }

    @Test
    @DisplayName("percentage cascade keeps the steps")
    void percentage_cascade_keeps_the_steps() {
        LineDiscount discount = LineDiscount.percentageCascade(
                List.of(new BigDecimal("10"), new BigDecimal("5")));

        assertThat(discount.kind()).isEqualTo(LineDiscount.LineDiscountKind.PERCENTAGE_CASCADE);
        assertThat(discount.percentageSteps()).containsExactly(new BigDecimal("10"), new BigDecimal("5"));
    }

    @Test
    @DisplayName("percentage cascade with an empty step list is rejected")
    void percentage_cascade_with_an_empty_step_list_is_rejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("percentage cascade with a percentage of zero is rejected")
    void percentage_cascade_with_a_percentage_of_zero_is_rejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of(new BigDecimal("0"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("between 0 and 100");
    }

    @Test
    @DisplayName("percentage cascade with a percentage above one hundred is rejected")
    void percentage_cascade_with_a_percentage_above_one_hundred_is_rejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of(new BigDecimal("101"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("between 0 and 100");
    }

    @Test
    @DisplayName("percentage cascade with more than two decimals is rejected")
    void percentage_cascade_with_more_than_two_decimals_is_rejected() {
        assertThatThrownBy(() -> LineDiscount.percentageCascade(List.of(new BigDecimal("10.001"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("more than 2 decimals");
    }

    @Test
    @DisplayName("fixed amount keeps the amount")
    void fixed_amount_keeps_the_amount() {
        Amount amount = Amount.create(new BigDecimal("12.50"), Currency.EUR);

        LineDiscount discount = LineDiscount.fixedAmount(amount);

        assertThat(discount.kind()).isEqualTo(LineDiscount.LineDiscountKind.FIXED_AMOUNT);
        assertThat(discount.fixedAmount()).isEqualTo(amount);
    }

    @Test
    @DisplayName("fixed amount with a null amount is rejected")
    void fixed_amount_with_a_null_amount_is_rejected() {
        assertThatThrownBy(() -> LineDiscount.fixedAmount(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be null");
    }

    @Test
    @DisplayName("calculate with no discount returns zero in the gross currency")
    void calculate_with_no_discount_returns_zero_in_the_gross_currency() {
        Amount discount = LineDiscount.none().calculateDiscountAmount(gross());

        assertThat(discount.value()).isEqualByComparingTo("0.00");
        assertThat(discount.currency()).isEqualTo(Currency.EUR);
    }

    @Test
    @DisplayName("calculate with a fixed amount returns that amount")
    void calculate_with_a_fixed_amount_returns_that_amount() {
        Amount fixed = Amount.create(new BigDecimal("12.50"), Currency.EUR);

        Amount discount = LineDiscount.fixedAmount(fixed).calculateDiscountAmount(gross());

        assertThat(discount).isEqualTo(fixed);
    }

    @Test
    @DisplayName("calculate with a percentage cascade discounts the remaining amount")
    void calculate_with_a_percentage_cascade_discounts_the_remaining_amount() {
        LineDiscount discount = LineDiscount.percentageCascade(
                List.of(new BigDecimal("10"), new BigDecimal("5")));

        Amount amount = discount.calculateDiscountAmount(gross());

        assertThat(amount.value()).isEqualByComparingTo("14.50");
        assertThat(amount.currency()).isEqualTo(Currency.EUR);
    }

    @Test
    @DisplayName("calculate with a fixed amount in another currency is rejected")
    void calculate_with_a_fixed_amount_in_another_currency_is_rejected() {
        LineDiscount discount = LineDiscount.fixedAmount(
                Amount.create(new BigDecimal("12.50"), Currency.USD));

        assertThatThrownBy(() -> discount.calculateDiscountAmount(gross()))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("currency");
    }

    @Test
    @DisplayName("the expression of a line without discount is empty")
    void the_expression_of_a_line_without_discount_is_empty() {
        assertThat(LineDiscount.none().expression()).isEmpty();
    }

    @Test
    @DisplayName("the expression of a percentage cascade joins the percentages")
    void the_expression_of_a_percentage_cascade_joins_the_percentages() {
        LineDiscount discount = LineDiscount.percentageCascade(
                List.of(new BigDecimal("10.00"), new BigDecimal("5.50")));

        assertThat(discount.expression()).isEqualTo("10%+5.5%");
    }

    @Test
    @DisplayName("the expression of a fixed amount includes the amount and the currency")
    void the_expression_of_a_fixed_amount_includes_the_amount_and_the_currency() {
        LineDiscount discount = LineDiscount.fixedAmount(
                Amount.create(new BigDecimal("12.50"), Currency.EUR));

        assertThat(discount.expression()).isEqualTo("12.50 EUR");
    }
}
