package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BillingSeriesTest {

    @Test
    @DisplayName("each constant exposes its code and description")
    void constants_expose_code_and_description() {
        assertThat(BillingSeries.MAIN.code()).isEqualTo(1);
        assertThat(BillingSeries.MAIN.description()).isEqualTo("Main");
        assertThat(BillingSeries.RECTIFYING.code()).isEqualTo(2);
        assertThat(BillingSeries.RECTIFYING.description()).isEqualTo("Rectifying");
        assertThat(BillingSeries.REVERSE_CHARGE.code()).isEqualTo(3);
        assertThat(BillingSeries.REVERSE_CHARGE.description()).isEqualTo("Reverse charge");
    }

    @Test
    @DisplayName("fromCode with a known code returns the matching series")
    void fromCode_with_known_code_returns_series() {
        assertThat(BillingSeries.fromCode(2)).isEqualTo(BillingSeries.RECTIFYING);
    }

    @Test
    @DisplayName("fromCode with an unknown code is rejected")
    void fromCode_with_unknown_code_is_rejected() {
        assertThatThrownBy(() -> BillingSeries.fromCode(99))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("unknown billing series code");
    }

    @Test
    @DisplayName("findByCode with an unknown code returns an empty optional")
    void findByCode_with_unknown_code_returns_empty() {
        assertThat(BillingSeries.findByCode(99)).isEmpty();
    }
}
