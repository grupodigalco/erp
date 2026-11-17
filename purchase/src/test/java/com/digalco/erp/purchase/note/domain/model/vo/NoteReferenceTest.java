package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("NoteReference value object")
class NoteReferenceTest {

    @Test
    @DisplayName("a reference carries the text it was built with")
    void aReferenceCarriesTheTextItWasBuiltWith() {
        assertThat(NoteReference.create("PED-1").value()).isEqualTo("PED-1");
    }

    @Test
    @DisplayName("a blank reference is rejected")
    void aBlankReferenceIsRejected() {
        assertThatThrownBy(() -> NoteReference.create("  "))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }
}
