package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BillingTypeColumnTranslator (BillingType → tipfac, 2 chars Wingest)")
class BillingTypeColumnTranslatorTest {

    @Test
    @DisplayName("DEPOSIT30 → 'D3' (NOT 'D30' — the TIPFAC varchar(2) cap forces the suffix to be truncated)")
    void billingType_DEPOSIT30_projects_to_D3() {
        String tipfac = BillingTypeColumnTranslator.toColumn(BillingType.DEPOSIT30);

        assertThat(tipfac)
                .as("DEPOSIT30 must project to 'D3', NOT 'D30' — TIPFAC is varchar(2) in the DDL")
                .isEqualTo("D3")
                .hasSize(2);
    }

    @Test
    @DisplayName("DAILY → 'DI'")
    void billingType_DAILY_projects_to_DI() {
        assertThat(BillingTypeColumnTranslator.toColumn(BillingType.DAILY))
                .isEqualTo("DI");
    }

    @Test
    @DisplayName("WEEKLY → 'SE'")
    void billingType_WEEKLY_projects_to_SE() {
        assertThat(BillingTypeColumnTranslator.toColumn(BillingType.WEEKLY))
                .isEqualTo("SE");
    }

    @Test
    @DisplayName("MONTHLY → 'ME'")
    void billingType_MONTHLY_projects_to_ME() {
        assertThat(BillingTypeColumnTranslator.toColumn(BillingType.MONTHLY))
                .isEqualTo("ME");
    }
}
