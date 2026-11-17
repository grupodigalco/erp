package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.PurchaseNoteFixtures;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.shared.domain.valueobjects.tax.WithholdingRate;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Withholding value object")
class WithholdingTest {

    @Test
    @DisplayName("the rate of the withholding is mandatory and its amounts are optional")
    void theRateOfTheWithholdingIsMandatoryAndItsAmountsAreOptional() {
        Withholding withholding = Withholding.create(WithholdingRate.of(new BigDecimal("15.00")), null, null);

        assertThat(withholding.rate().value()).isEqualByComparingTo("15.00");
        assertThat(withholding.base()).isNull();
        assertThat(withholding.amount()).isNull();
    }

    @Test
    @DisplayName("an absent rate is rejected")
    void anAbsentRateIsRejected() {
        assertThatThrownBy(() -> Withholding.create(null, PurchaseNoteFixtures.amount("30.00"), null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("withholding.rate");
    }
}
