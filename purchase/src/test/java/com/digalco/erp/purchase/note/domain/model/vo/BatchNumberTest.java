package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("BatchNumber value object")
class BatchNumberTest {

    @Test
    @DisplayName("a batch number carries the code it was built with")
    void aBatchNumberCarriesTheCodeItWasBuiltWith() {
        assertThat(BatchNumber.create("LOTE-1").value()).isEqualTo("LOTE-1");
    }

    @Test
    @DisplayName("an absent batch number is rejected")
    void anAbsentBatchNumberIsRejected() {
        assertThatThrownBy(() -> BatchNumber.create(null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("batchNumber");
    }

    @Test
    @DisplayName("a batch number with a blank is rejected")
    void aBatchNumberWithABlankIsRejected() {
        assertThatThrownBy(() -> BatchNumber.create("LOTE 1"))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain spaces");
    }
}
