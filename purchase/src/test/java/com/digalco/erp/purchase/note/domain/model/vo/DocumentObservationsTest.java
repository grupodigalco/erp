package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DocumentObservations value object")
class DocumentObservationsTest {

    @Test
    @DisplayName("the two observation texts are optional")
    void theTwoObservationTextsAreOptional() {
        DocumentObservations observations = DocumentObservations.create(null, null);

        assertThat(observations.publicObservations()).isNull();
        assertThat(observations.internalObservations()).isNull();
    }

    @Test
    @DisplayName("the empty observations carry no text")
    void theEmptyObservationsCarryNoText() {
        assertThat(DocumentObservations.empty().publicObservations()).isNull();
    }
}
