package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidObservationTextException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ObservationText value object")
class ObservationTextTest {

    @Test
    @DisplayName("an observation carries the text it was built with")
    void anObservationCarriesTheTextItWasBuiltWith() {
        assertThat(ObservationText.create("Entregado en obra").value()).isEqualTo("Entregado en obra");
    }

    @Test
    @DisplayName("a blank observation is rejected")
    void aBlankObservationIsRejected() {
        assertThatThrownBy(() -> ObservationText.create(" "))
                .isInstanceOf(InvalidObservationTextException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("the rejected observation exposes its value and its reason")
    void theRejectedObservationExposesItsValueAndItsReason() {
        InvalidObservationTextException exception = new InvalidObservationTextException(" ", "must not be blank");

        assertThat(exception.value()).isEqualTo(" ");
        assertThat(exception.reason()).isEqualTo("must not be blank");
    }
}
