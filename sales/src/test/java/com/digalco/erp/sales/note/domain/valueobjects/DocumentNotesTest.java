package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentNotesTest {

    @Test
    @DisplayName("create with the two notes exposes them through the accessors")
    void create_with_the_two_notes_exposes_them_through_the_accessors() {
        NoteText publicNotes = NoteText.create("public");
        NoteText internalNotes = NoteText.create("internal");

        DocumentNotes notes = DocumentNotes.create(publicNotes, internalNotes);

        assertThat(notes.publicNotes()).isEqualTo(publicNotes);
        assertThat(notes.internalNotes()).isEqualTo(internalNotes);
    }

    @Test
    @DisplayName("create with null notes leaves every accessor null")
    void create_with_null_notes_leaves_every_accessor_null() {
        DocumentNotes notes = DocumentNotes.create(null, null);

        assertThat(notes.publicNotes()).isNull();
        assertThat(notes.internalNotes()).isNull();
    }

    @Test
    @DisplayName("empty leaves every accessor null")
    void empty_leaves_every_accessor_null() {
        DocumentNotes notes = DocumentNotes.empty();

        assertThat(notes.publicNotes()).isNull();
        assertThat(notes.internalNotes()).isNull();
    }

    @Test
    @DisplayName("two empty document notes are equal")
    void two_empty_document_notes_are_equal() {
        assertThat(DocumentNotes.empty()).isEqualTo(DocumentNotes.empty());
    }
}
