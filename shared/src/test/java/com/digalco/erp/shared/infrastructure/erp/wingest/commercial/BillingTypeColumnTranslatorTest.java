package com.digalco.erp.shared.infrastructure.erp.wingest.commercial;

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

    @Test
    @DisplayName("'DI' → DAILY (the read path reverses the very same correspondence)")
    void column_DI_resolves_to_DAILY() {
        assertThat(BillingTypeColumnTranslator.toDomain("DI"))
                .isEqualTo(BillingType.DAILY);
    }

    @Test
    @DisplayName("'SE' → WEEKLY")
    void column_SE_resolves_to_WEEKLY() {
        assertThat(BillingTypeColumnTranslator.toDomain("SE"))
                .isEqualTo(BillingType.WEEKLY);
    }

    @Test
    @DisplayName("'ME' → MONTHLY")
    void column_ME_resolves_to_MONTHLY() {
        assertThat(BillingTypeColumnTranslator.toDomain("ME"))
                .isEqualTo(BillingType.MONTHLY);
    }

    @Test
    @DisplayName("'D3' → DEPOSIT30")
    void column_D3_resolves_to_DEPOSIT30() {
        assertThat(BillingTypeColumnTranslator.toDomain("D3"))
                .isEqualTo(BillingType.DEPOSIT30);
    }

    @Test
    @DisplayName("an unknown column falls back to the documented default billing type")
    void column_unknown_resolves_to_default_billing_type() {
        assertThat(BillingTypeColumnTranslator.toDomain("ZZ"))
                .isEqualTo(CommercialReadDefaults.DEFAULT_BILLING_TYPE);
    }

    @Test
    @DisplayName("a null column falls back to the documented default billing type")
    void column_null_resolves_to_default_billing_type() {
        assertThat(BillingTypeColumnTranslator.toDomain(null))
                .isEqualTo(CommercialReadDefaults.DEFAULT_BILLING_TYPE);
    }
}
