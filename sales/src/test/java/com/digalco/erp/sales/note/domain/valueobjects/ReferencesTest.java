package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReferencesTest {

    @Test
    @DisplayName("create with the three references exposes them through the accessors")
    void create_with_the_three_references_exposes_them_through_the_accessors() {
        NoteReference orderReference = NoteReference.create("ORD-1");
        NoteReference customerOrderReference = NoteReference.create("CUST-1");
        NoteReference webOrderReference = NoteReference.create("WEB-1");

        References references = References.create(orderReference, customerOrderReference, webOrderReference);

        assertThat(references.orderReference()).isEqualTo(orderReference);
        assertThat(references.customerOrderReference()).isEqualTo(customerOrderReference);
        assertThat(references.webOrderReference()).isEqualTo(webOrderReference);
    }

    @Test
    @DisplayName("create with null references leaves every accessor null")
    void create_with_null_references_leaves_every_accessor_null() {
        References references = References.create(null, null, null);

        assertThat(references.orderReference()).isNull();
        assertThat(references.customerOrderReference()).isNull();
        assertThat(references.webOrderReference()).isNull();
    }

    @Test
    @DisplayName("empty leaves every accessor null")
    void empty_leaves_every_accessor_null() {
        References references = References.empty();

        assertThat(references.orderReference()).isNull();
        assertThat(references.customerOrderReference()).isNull();
        assertThat(references.webOrderReference()).isNull();
    }

    @Test
    @DisplayName("two empty references are equal")
    void two_empty_references_are_equal() {
        assertThat(References.empty()).isEqualTo(References.empty());
    }
}
