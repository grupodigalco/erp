package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Tracking value object")
class TrackingTest {

    @Test
    @DisplayName("the tracking carries its code and its optional url")
    void theTrackingCarriesItsCodeAndItsOptionalUrl() {
        Tracking tracking = Tracking.create("TRK-1", "https://envio.example/1");

        assertThat(tracking.code()).isEqualTo("TRK-1");
        assertThat(tracking.url()).isEqualTo("https://envio.example/1");
    }

    @Test
    @DisplayName("a blank tracking code is rejected")
    void aBlankTrackingCodeIsRejected() {
        assertThatThrownBy(() -> Tracking.create(" ", null))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    @DisplayName("a blank tracking url is rejected when it is present")
    void aBlankTrackingUrlIsRejectedWhenItIsPresent() {
        assertThatThrownBy(() -> Tracking.create("TRK-1", " "))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not be blank when present");
    }
}
