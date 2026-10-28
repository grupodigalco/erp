package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PackageCountTest {

    @Test
    @DisplayName("create with a positive count returns the package count")
    void create_with_positive_count_returns_package_count() {
        assertThat(PackageCount.create(1).value()).isEqualTo(1);
    }

    @Test
    @DisplayName("create with zero is rejected")
    void create_with_zero_is_rejected() {
        assertThatThrownBy(() -> PackageCount.create(0))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }

    @Test
    @DisplayName("create with a negative count is rejected")
    void create_with_negative_count_is_rejected() {
        assertThatThrownBy(() -> PackageCount.create(-1))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }
}
