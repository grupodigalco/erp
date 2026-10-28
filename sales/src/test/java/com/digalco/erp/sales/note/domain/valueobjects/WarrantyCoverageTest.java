package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("WarrantyCoverage value object")
class WarrantyCoverageTest {

    @Test
    @DisplayName("none has no warranty type and zero days")
    void none_has_no_warranty_type_and_zero_days() {
        WarrantyCoverage coverage = WarrantyCoverage.none();

        assertThat(coverage.type()).isEqualTo(WarrantyType.NONE);
        assertThat(coverage.days()).isZero();
    }

    @Test
    @DisplayName("standard keeps the warranty type and the days")
    void standard_keeps_the_warranty_type_and_the_days() {
        WarrantyCoverage coverage = WarrantyCoverage.standard(365);

        assertThat(coverage.type()).isEqualTo(WarrantyType.STANDARD);
        assertThat(coverage.days()).isEqualTo(365);
    }

    @Test
    @DisplayName("return period keeps the warranty type and the days")
    void return_period_keeps_the_warranty_type_and_the_days() {
        WarrantyCoverage coverage = WarrantyCoverage.returnPeriod(15);

        assertThat(coverage.type()).isEqualTo(WarrantyType.RETURN_PERIOD);
        assertThat(coverage.days()).isEqualTo(15);
    }

    @Test
    @DisplayName("extended keeps the warranty type and the days")
    void extended_keeps_the_warranty_type_and_the_days() {
        WarrantyCoverage coverage = WarrantyCoverage.extended(730);

        assertThat(coverage.type()).isEqualTo(WarrantyType.EXTENDED);
        assertThat(coverage.days()).isEqualTo(730);
    }

    @Test
    @DisplayName("in situ keeps the warranty type and the days")
    void in_situ_keeps_the_warranty_type_and_the_days() {
        WarrantyCoverage coverage = WarrantyCoverage.inSitu(90);

        assertThat(coverage.type()).isEqualTo(WarrantyType.IN_SITU);
        assertThat(coverage.days()).isEqualTo(90);
    }

    @Test
    @DisplayName("only the none warranty type does not print")
    void only_the_none_warranty_type_does_not_print() {
        assertThat(WarrantyType.NONE.prints()).isFalse();
        assertThat(WarrantyType.STANDARD.prints()).isTrue();
        assertThat(WarrantyType.RETURN_PERIOD.prints()).isTrue();
        assertThat(WarrantyType.EXTENDED.prints()).isTrue();
        assertThat(WarrantyType.IN_SITU.prints()).isTrue();
    }

    @Test
    @DisplayName("create with a null warranty type is rejected")
    void create_with_a_null_warranty_type_is_rejected() {
        assertThatThrownBy(() -> WarrantyCoverage.create(null, 10))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("type");
    }

    @Test
    @DisplayName("create with negative days is rejected")
    void create_with_negative_days_is_rejected() {
        assertThatThrownBy(() -> WarrantyCoverage.create(WarrantyType.STANDARD, -1))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be negative");
    }

    @Test
    @DisplayName("create with the none warranty type and days is rejected")
    void create_with_the_none_warranty_type_and_days_is_rejected() {
        assertThatThrownBy(() -> WarrantyCoverage.create(WarrantyType.NONE, 10))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be zero");
    }
}
