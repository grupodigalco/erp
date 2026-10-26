package com.digalco.erp.catalog.domain.valueobjects;

import com.digalco.erp.catalog.domain.exception.InvalidWarrantyDaysException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("WarrantyDays value object")
class WarrantyDaysTest {

    @Test
    @DisplayName("create with a positive value keeps the value")
    void create_with_positive_value_keeps_the_value() {
        assertThat(WarrantyDays.create(365).value()).isEqualTo(365);
    }

    @Test
    @DisplayName("create with a value below minus one throws InvalidWarrantyDaysException")
    void create_with_value_below_minus_one_throws_invalid_warranty_days_exception() {
        assertThatThrownBy(() -> WarrantyDays.create(-2))
                .isInstanceOf(InvalidWarrantyDaysException.class)
                .hasMessage("Invalid warranty days '-2': must be greater than or equal to -1");
    }

    @Test
    @DisplayName("create with a value above the maximum throws InvalidWarrantyDaysException")
    void create_with_value_above_maximum_throws_invalid_warranty_days_exception() {
        assertThatThrownBy(() -> WarrantyDays.create(1827))
                .isInstanceOf(InvalidWarrantyDaysException.class)
                .hasMessage("Invalid warranty days '1827': must not exceed 1826 days");
    }

    @Test
    @DisplayName("create with exactly the maximum is valid")
    void create_with_exactly_the_maximum_is_valid() {
        assertThat(WarrantyDays.create(WarrantyDays.MAX_DAYS).value()).isEqualTo(1826);
    }

    @Test
    @DisplayName("create with minus one marks the product as without warranty")
    void create_with_minus_one_marks_the_product_as_without_warranty() {
        WarrantyDays warrantyDays = WarrantyDays.create(WarrantyDays.NO_WARRANTY);

        assertThat(warrantyDays.isWithoutWarranty()).isTrue();
        assertThat(warrantyDays.hasWarranty()).isFalse();
    }

    @Test
    @DisplayName("create with zero days still counts as having warranty")
    void create_with_zero_days_still_counts_as_having_warranty() {
        WarrantyDays warrantyDays = WarrantyDays.create(WarrantyDays.ZERO);

        assertThat(warrantyDays.hasWarranty()).isTrue();
        assertThat(warrantyDays.isWithoutWarranty()).isFalse();
    }

    @Test
    @DisplayName("canonical constructor accepts a value below the minimum without validating")
    void canonical_constructor_accepts_value_below_minimum_without_validating() {
        assertThat(new WarrantyDays(-99).value()).isEqualTo(-99);
    }

    @Test
    @DisplayName("canonical constructor accepts a value above the maximum without validating")
    void canonical_constructor_accepts_value_above_maximum_without_validating() {
        assertThat(new WarrantyDays(9999).value()).isEqualTo(9999);
    }
}
