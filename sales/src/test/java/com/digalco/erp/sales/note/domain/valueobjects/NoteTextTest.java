package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class NoteTextTest {

    @Test
    @DisplayName("create with a non-blank text returns the note text")
    void create_with_non_blank_text_returns_note_text() {
        assertThat(NoteText.create("hello").value()).isEqualTo("hello");
    }

    @Test
    @DisplayName("create with a blank text is rejected")
    void create_with_blank_text_is_rejected() {
        assertThatThrownBy(() -> NoteText.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with a null text is rejected")
    void create_with_null_text_is_rejected() {
        assertThatThrownBy(() -> NoteText.create(null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }
}
