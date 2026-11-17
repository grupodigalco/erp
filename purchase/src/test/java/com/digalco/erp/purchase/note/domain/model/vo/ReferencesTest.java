package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("References value object")
class ReferencesTest {

    @Test
    @DisplayName("the three references of the document are optional")
    void theThreeReferencesOfTheDocumentAreOptional() {
        References references = References.create(null, null, null);

        assertThat(references.orderReference()).isNull();
        assertThat(references.customerOrderReference()).isNull();
        assertThat(references.webOrderReference()).isNull();
    }

    @Test
    @DisplayName("the empty references carry no value")
    void theEmptyReferencesCarryNoValue() {
        assertThat(References.empty().orderReference()).isNull();
    }
}
