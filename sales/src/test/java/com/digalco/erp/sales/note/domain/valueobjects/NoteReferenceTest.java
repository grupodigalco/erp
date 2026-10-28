package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoteReferenceTest {

    @Test
    @DisplayName("create with a non-blank reference returns the note reference")
    void create_with_non_blank_reference_returns_note_reference() {
        assertThat(NoteReference.create("REF-1").value()).isEqualTo("REF-1");
    }

    @Test
    @DisplayName("create with a null reference is rejected")
    void create_with_null_reference_is_rejected() {
        assertThatThrownBy(() -> NoteReference.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with a blank reference is rejected")
    void create_with_blank_reference_is_rejected() {
        assertThatThrownBy(() -> NoteReference.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }
}
