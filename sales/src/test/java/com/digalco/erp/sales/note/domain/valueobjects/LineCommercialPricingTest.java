package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineCommercialPricing value object")
class LineCommercialPricingTest {

    private static Amount unitPrice() {
        return Amount.create(new BigDecimal("50.00"), Currency.EUR);
    }

    private static Amount unitCost() {
        return Amount.create(new BigDecimal("20.00"), Currency.EUR);
    }

    @Test
    @DisplayName("create computes the line total from the unit price and the quantity")
    void create_computes_the_line_total_from_the_unit_price_and_the_quantity() {
        LineCommercialPricing pricing = LineCommercialPricing.create(unitCost(), unitPrice(),
                LineDiscount.none(), Quantity.create(new BigDecimal("2")));

        assertThat(pricing.lineTotal().value()).isEqualByComparingTo("100.00");
        assertThat(pricing.lineTotal().currency()).isEqualTo(Currency.EUR);
        assertThat(pricing.unitCost()).isEqualTo(unitCost());
        assertThat(pricing.unitPrice()).isEqualTo(unitPrice());
    }

    @Test
    @DisplayName("create subtracts the discount from the gross amount")
    void create_subtracts_the_discount_from_the_gross_amount() {
        LineCommercialPricing pricing = LineCommercialPricing.create(unitCost(), unitPrice(),
                LineDiscount.percentageCascade(List.of(new BigDecimal("10"), new BigDecimal("5"))),
                Quantity.create(new BigDecimal("2")));

        assertThat(pricing.lineTotal().value()).isEqualByComparingTo("85.50");
    }

    @Test
    @DisplayName("create with a null discount is rejected")
    void create_with_a_null_discount_is_rejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(unitCost(), unitPrice(), null,
                Quantity.create(new BigDecimal("1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("discount");
    }

    @Test
    @DisplayName("create with a null quantity is rejected")
    void create_with_a_null_quantity_is_rejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(unitCost(), unitPrice(), LineDiscount.none(), null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("create with a unit cost in another currency is rejected")
    void create_with_a_unit_cost_in_another_currency_is_rejected() {
        Amount foreignCost = Amount.create(new BigDecimal("20.00"), Currency.USD);

        assertThatThrownBy(() -> LineCommercialPricing.create(foreignCost, unitPrice(), LineDiscount.none(),
                Quantity.create(new BigDecimal("1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("currency");
    }

    @Test
    @DisplayName("create with a negative gross amount is rejected")
    void create_with_a_negative_gross_amount_is_rejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(unitCost(), unitPrice(), LineDiscount.none(),
                Quantity.create(new BigDecimal("-2"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("create with a discount greater than the gross amount is rejected")
    void create_with_a_discount_greater_than_the_gross_amount_is_rejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(unitCost(), unitPrice(),
                LineDiscount.fixedAmount(Amount.create(new BigDecimal("80.00"), Currency.EUR)),
                Quantity.create(new BigDecimal("1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("discount");
    }

    @Test
    @DisplayName("create with a fixed discount in another currency is rejected")
    void create_with_a_fixed_discount_in_another_currency_is_rejected() {
        assertThatThrownBy(() -> LineCommercialPricing.create(unitCost(), unitPrice(),
                LineDiscount.fixedAmount(Amount.create(new BigDecimal("5.00"), Currency.USD)),
                Quantity.create(new BigDecimal("1"))))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("currency");
    }
}
