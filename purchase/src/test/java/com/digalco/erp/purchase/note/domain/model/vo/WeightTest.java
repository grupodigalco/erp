package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Weight value object")
class WeightTest {

    @Test
    @DisplayName("a weight is stored with three decimals")
    void aWeightIsStoredWithThreeDecimals() {
        assertThat(Weight.create(new BigDecimal("1.5")).kilograms()).isEqualByComparingTo("1.500");
    }

    @Test
    @DisplayName("the zero weight is the zero of the weight scale")
    void theZeroWeightIsTheZeroOfTheWeightScale() {
        assertThat(Weight.ZERO.kilograms()).isEqualByComparingTo("0.000");
    }

    @Test
    @DisplayName("a negative weight is rejected")
    void aNegativeWeightIsRejected() {
        assertThatThrownBy(() -> Weight.create(new BigDecimal("-1")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("a weight with more than three decimals is rejected")
    void aWeightWithMoreThanThreeDecimalsIsRejected() {
        assertThatThrownBy(() -> Weight.create(new BigDecimal("1.0001")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("more than 3 decimals");
    }
}
