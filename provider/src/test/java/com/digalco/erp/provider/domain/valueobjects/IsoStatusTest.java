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
}