package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("VatRate value object")
class VatRateTest {

    @Test
    @DisplayName("a rate is stored with two decimals")
    void aRateIsStoredWithTwoDecimals() {
        assertThat(VatRate.create(new BigDecimal("21")).value()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("the zero rate is the zero of the money scale")
    void theZeroRateIsTheZeroOfTheMoneyScale() {
        assertThat(VatRate.zero().value()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("a negative rate is rejected")
    void aNegativeRateIsRejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("-1")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("negative");
    }

    @Test
    @DisplayName("a rate above one hundred is rejected")
    void aRateAboveOneHundredIsRejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("101")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("above 100");
    }

    @Test
    @DisplayName("a rate with more than two decimals is rejected")
    void aRateWithMoreThanTwoDecimalsIsRejected() {
        assertThatThrownBy(() -> VatRate.create(new BigDecimal("21.001")))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("more than 2 decimals");
    }
}
