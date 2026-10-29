package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("BatchNumber value object")
class BatchNumberTest {

    @Test
    @DisplayName("create with a value returns the batch number")
    void create_with_a_value_returns_the_batch_number() {
        assertThat(BatchNumber.create("B-001").value()).isEqualTo("B-001");
    }

    @Test
    @DisplayName("create with a null value is rejected")
    void create_with_a_null_value_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create(null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("batchNumber");
    }

    @Test
    @DisplayName("create with an empty value is rejected")
    void create_with_an_empty_value_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create(""))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("create with a blank value is rejected")
    void create_with_a_blank_value_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("create with a leading space is rejected")
    void create_with_a_leading_space_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create(" B1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain spaces");
    }

    @Test
    @DisplayName("create with an inner space is rejected")
    void create_with_an_inner_space_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create("B 1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain spaces");
    }

    @Test
    @DisplayName("create with a trailing space is rejected")
    void create_with_a_trailing_space_is_rejected() {
        assertThatThrownBy(() -> BatchNumber.create("B1 "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain spaces");
    }
}
