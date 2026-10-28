package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VatExemptionTest {

    @Test
    @DisplayName("the exemption exposes the NONE and EXEMPT constants")
    void exemption_exposes_none_and_exempt_constants() {
        assertThat(VatExemption.values())
                .containsExactly(VatExemption.NONE, VatExemption.EXEMPT);
    }
}
