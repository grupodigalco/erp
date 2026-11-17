package com.digalco.erp.purchase.note.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Purchase note decimal policy")
class PurchaseNoteDecimalPolicyTest {

    @Test
    @DisplayName("the quantity of a purchase note uses the shared scale of three decimals")
    void theQuantityOfAPurchaseNoteUsesTheSharedScaleOfThreeDecimals() {
        Quantity quantity = Quantity.create(new BigDecimal("2.000"));

        assertThat(quantity.value().scale()).isEqualTo(3);
    }

    @Test
    @DisplayName("the money scale of the bridge is the only owner of the scale of an amount")
    void theMoneyScaleOfTheBridgeIsTheOnlyOwnerOfTheScaleOfAnAmount() {
        assertThat(DecimalScales.MONEY_SCALE).isEqualTo(2);
        assertThat(DecimalScales.scale(new BigDecimal("1.005"), DecimalScales.MONEY_SCALE))
                .isEqualByComparingTo("1.01");
    }
}
