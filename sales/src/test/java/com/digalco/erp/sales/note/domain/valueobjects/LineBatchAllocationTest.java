package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineBatchAllocation value object")
class LineBatchAllocationTest {

    @Test
    @DisplayName("create with a batch number and a quantity exposes both components")
    void create_with_a_batch_number_and_a_quantity_exposes_both_components() {
        LineBatchAllocation allocation = LineBatchAllocation.create(BatchNumber.create("B-001"),
                Quantity.create(new BigDecimal("10")));

        assertThat(allocation.batchNumber()).isEqualTo(BatchNumber.create("B-001"));
        assertThat(allocation.quantity()).isEqualTo(Quantity.create(new BigDecimal("10")));
    }

    @Test
    @DisplayName("create with a null batch number is rejected")
    void create_with_a_null_batch_number_is_rejected() {
        assertThatThrownBy(() -> LineBatchAllocation.create(null, Quantity.create(new BigDecimal("10"))))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("batchNumber");
    }

    @Test
    @DisplayName("create with a null quantity is rejected")
    void create_with_a_null_quantity_is_rejected() {
        assertThatThrownBy(() -> LineBatchAllocation.create(BatchNumber.create("B-001"), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("create with a zero quantity is rejected")
    void create_with_a_zero_quantity_is_rejected() {
        assertThatThrownBy(() -> LineBatchAllocation.create(BatchNumber.create("B-001"),
                new Quantity(java.math.BigDecimal.ZERO)))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be zero");
    }
}
