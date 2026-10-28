package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoteNumberTest {

    @Test
    @DisplayName("create with a positive number returns the note number")
    void create_with_positive_number_returns_note_number() {
        assertThat(NoteNumber.create(1).value()).isEqualTo(1);
    }

    @Test
    @DisplayName("create with zero is rejected")
    void create_with_zero_is_rejected() {
        assertThatThrownBy(() -> NoteNumber.create(0))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }

    @Test
    @DisplayName("create with a negative number is rejected")
    void create_with_negative_number_is_rejected() {
        assertThatThrownBy(() -> NoteNumber.create(-1))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must be greater than 0");
    }
}
