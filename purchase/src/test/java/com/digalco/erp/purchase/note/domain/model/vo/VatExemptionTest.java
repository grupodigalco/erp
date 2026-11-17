package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("VatExemption enum")
class VatExemptionTest {

    @Test
    @DisplayName("the exemption of a document is either none or exempt")
    void theExemptionOfADocumentIsEitherNoneOrExempt() {
        assertThat(VatExemption.values()).containsExactly(VatExemption.NONE, VatExemption.EXEMPT);
    }
}
