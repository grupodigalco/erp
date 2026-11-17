package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("LineBatchAllocation value object")
class LineBatchAllocationTest {

    @Test
    @DisplayName("the allocation carries its batch and its quantity")
    void theAllocationCarriesItsBatchAndItsQuantity() {
        LineBatchAllocation allocation = LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                Quantity.create(new BigDecimal("2.000")));

        assertThat(allocation.batchNumber().value()).isEqualTo("LOTE-1");
        assertThat(allocation.quantity().value()).isEqualByComparingTo("2.000");
    }

    @Test
    @DisplayName("an absent batch is rejected")
    void anAbsentBatchIsRejected() {
        assertThatThrownBy(() -> LineBatchAllocation.create(null, Quantity.create(new BigDecimal("1.000"))))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("batchNumber");
    }

    @Test
    @DisplayName("a zero allocation is rejected")
    void aZeroAllocationIsRejected() {
        assertThatThrownBy(() -> LineBatchAllocation.create(BatchNumber.create("LOTE-1"),
                new Quantity(BigDecimal.ZERO.setScale(3))))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be zero");
    }
}
