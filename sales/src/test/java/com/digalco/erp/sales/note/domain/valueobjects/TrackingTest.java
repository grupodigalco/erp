package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackingTest {

    @Test
    @DisplayName("create with a code and a url returns the tracking")
    void create_with_code_and_url_returns_tracking() {
        Tracking tracking = Tracking.create("TRK-1", "https://tracking.example/TRK-1");

        assertThat(tracking.code()).isEqualTo("TRK-1");
        assertThat(tracking.url()).isEqualTo("https://tracking.example/TRK-1");
    }

    @Test
    @DisplayName("create with a null url returns the tracking without url")
    void create_with_null_url_returns_tracking_without_url() {
        Tracking tracking = Tracking.create("TRK-1", null);

        assertThat(tracking.code()).isEqualTo("TRK-1");
        assertThat(tracking.url()).isNull();
    }

    @Test
    @DisplayName("create with a blank code is rejected")
    void create_with_blank_code_is_rejected() {
        assertThatThrownBy(() -> Tracking.create("   ", null))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("tracking.code");
    }

    @Test
    @DisplayName("create with a blank url is rejected")
    void create_with_blank_url_is_rejected() {
        assertThatThrownBy(() -> Tracking.create("TRK-1", "   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("tracking.url");
    }
}
