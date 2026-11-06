package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("BillingSeriesColumnTranslator (BillingSeries <-> albfacca.SERFAC)")
class BillingSeriesColumnTranslatorTest {

    @Test
    @DisplayName("the main series is written as the physical value 1")
    void the_main_series_is_written_as_the_physical_value_one() {
        assertThat(BillingSeriesColumnTranslator.toColumn(BillingSeries.MAIN)).isEqualTo(1);
    }

    @Test
    @DisplayName("the rectifying series is written as the physical value 2")
    void the_rectifying_series_is_written_as_the_physical_value_two() {
        assertThat(BillingSeriesColumnTranslator.toColumn(BillingSeries.RECTIFYING)).isEqualTo(2);
    }

    @Test
    @DisplayName("the reverse charge series is written as the physical value 3")
    void the_reverse_charge_series_is_written_as_the_physical_value_three() {
        assertThat(BillingSeriesColumnTranslator.toColumn(BillingSeries.REVERSE_CHARGE)).isEqualTo(3);
    }

    @Test
    @DisplayName("the physical value 1 is read back as the main series")
    void the_physical_value_one_is_read_back_as_the_main_series() {
        assertThat(BillingSeriesColumnTranslator.toDomain(1)).contains(BillingSeries.MAIN);
    }

    @Test
    @DisplayName("the physical value 2 is read back as the rectifying series")
    void the_physical_value_two_is_read_back_as_the_rectifying_series() {
        assertThat(BillingSeriesColumnTranslator.toDomain(2)).contains(BillingSeries.RECTIFYING);
    }

    @Test
    @DisplayName("the physical value 3 is read back as the reverse charge series")
    void the_physical_value_three_is_read_back_as_the_reverse_charge_series() {
        assertThat(BillingSeriesColumnTranslator.toDomain(3)).contains(BillingSeries.REVERSE_CHARGE);
    }

    @Test
    @DisplayName("every series survives the round trip through the physical column")
    void every_series_survives_the_round_trip_through_the_physical_column() {
        for (BillingSeries series : BillingSeries.values()) {
            assertThat(BillingSeriesColumnTranslator.toDomain(BillingSeriesColumnTranslator.toColumn(series)))
                    .contains(series);
        }
    }

    @Test
    @DisplayName("an absent physical value is read as an absent series")
    void an_absent_physical_value_is_read_as_an_absent_series() {
        assertThat(BillingSeriesColumnTranslator.toDomain(null)).isEmpty();
    }

    @Test
    @DisplayName("an unknown physical value is read as an absent series instead of failing")
    void an_unknown_physical_value_is_read_as_an_absent_series_instead_of_failing() {
        assertThat(BillingSeriesColumnTranslator.toDomain(99)).isEmpty();
    }
}
