package com.digalco.erp.provider.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("IsoStatus enum")
class IsoStatusTest {

    @Test
    @DisplayName("declares exactly six values in declaration order")
    void declaresSixValues() {
        assertThat(IsoStatus.values()).containsExactly(
                IsoStatus.NONE,
                IsoStatus.CERTIFICATE_APPROVED,
                IsoStatus.HISTORY_APPROVED,
                IsoStatus.TRIAL_APPROVED,
                IsoStatus.REJECTED_APPROVED,
                IsoStatus.REJECTED);
    }

    @Test
    @DisplayName("every description is written in English")
    void everyDescriptionIsWrittenInEnglish() {
        assertThat(IsoStatus.NONE.description()).isEmpty();
        assertThat(IsoStatus.CERTIFICATE_APPROVED.description()).isEqualTo("Approved by certificate/ISO");
        assertThat(IsoStatus.HISTORY_APPROVED.description()).isEqualTo("Approved by history");
        assertThat(IsoStatus.TRIAL_APPROVED.description()).isEqualTo("Approved by trial period");
        assertThat(IsoStatus.REJECTED_APPROVED.description()).isEqualTo("Approved after rejection");
        assertThat(IsoStatus.REJECTED.description()).isEqualTo("Suspended");
    }
}