package com.digalco.erp.purchase.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Purchase note decimal policy")
class PurchaseNoteDecimalPolicyTest {

    @Test
    @DisplayName("a monetary amount rounds a recurring decimal half up at the money scale")
    void a_monetary_amount_rounds_a_recurring_decimal_half_up() {
        MonetaryAmount amount = MonetaryAmount.create(new BigDecimal("0.125"));

        assertThat(amount.value()).isEqualByComparingTo("0.13");
        assertThat(amount.value().scale()).isEqualTo(2);
        assertThat(MonetaryAmount.create(new BigDecimal("2.675")).value()).isEqualByComparingTo("2.68");
        assertThat(MonetaryAmount.create(new BigDecimal("1.005")).value()).isEqualByComparingTo("1.01");
    }

    @Test
    @DisplayName("a negative monetary amount is rejected")
    void a_negative_monetary_amount_is_rejected() {
        assertThatThrownBy(() -> MonetaryAmount.create(new BigDecimal("-0.13")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("a quantity keeps the six decimals of the purchase note")
    void a_quantity_keeps_the_six_decimals_of_the_purchase_note() {
        Quantity quantity = Quantity.create(new BigDecimal("2.5"));

        assertThat(quantity.value()).isEqualByComparingTo("2.500000");
        assertThat(quantity.value().scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("a negative quantity is rejected")
    void a_negative_quantity_is_rejected() {
        assertThatThrownBy(() -> Quantity.create(new BigDecimal("-1.5")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("the shared amount and the purchase monetary amount store the same value")
    void the_shared_amount_and_the_purchase_monetary_amount_store_the_same_value() {
        BigDecimal input = new BigDecimal("2.675");

        Amount shared = Amount.create(input, Currency.EUR);
        MonetaryAmount purchase = MonetaryAmount.create(input);

        assertThat(shared.value()).isEqualByComparingTo(purchase.value());
        assertThat(shared.value().scale()).isEqualTo(purchase.value().scale());
    }
}
