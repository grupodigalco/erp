package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidObservationTextException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ObservationTextTest {

    @Test
    @DisplayName("create with a non-blank text returns the observation text")
    void create_with_non_blank_text_returns_observation_text() {
        assertThat(ObservationText.create("hello").value()).isEqualTo("hello");
    }

    @Test
    @DisplayName("create with a blank text is rejected")
    void create_with_blank_text_is_rejected() {
        assertThatThrownBy(() -> ObservationText.create("   "))
                .isInstanceOf(InvalidObservationTextException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("create with a null text is rejected")
    void create_with_null_text_is_rejected() {
        assertThatThrownBy(() -> ObservationText.create(null))
                .isInstanceOf(InvalidObservationTextException.class)
                .hasMessageContaining("must not be blank");
    }
}
