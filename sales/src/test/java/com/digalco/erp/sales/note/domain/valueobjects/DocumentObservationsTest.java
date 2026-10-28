package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;

import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentObservationsTest {

    @Test
    @DisplayName("create with the two observations exposes them through the accessors")
    void create_with_the_two_observations_exposes_them_through_the_accessors() {
        ObservationText publicObservations = ObservationText.create("public");
        ObservationText internalObservations = ObservationText.create("internal");

        DocumentObservations observations = DocumentObservations.create(publicObservations,
                internalObservations);

        assertThat(observations.publicObservations()).isEqualTo(publicObservations);
        assertThat(observations.internalObservations()).isEqualTo(internalObservations);
    }

    @Test
    @DisplayName("create with null observations leaves every accessor null")
    void create_with_null_observations_leaves_every_accessor_null() {
        DocumentObservations observations = DocumentObservations.create(null, null);

        assertThat(observations.publicObservations()).isNull();
        assertThat(observations.internalObservations()).isNull();
    }

    @Test
    @DisplayName("empty leaves every accessor null")
    void empty_leaves_every_accessor_null() {
        DocumentObservations observations = DocumentObservations.empty();

        assertThat(observations.publicObservations()).isNull();
        assertThat(observations.internalObservations()).isNull();
    }

    @Test
    @DisplayName("two empty document observations are equal")
    void two_empty_document_observations_are_equal() {
        assertThat(DocumentObservations.empty()).isEqualTo(DocumentObservations.empty());
    }
}
