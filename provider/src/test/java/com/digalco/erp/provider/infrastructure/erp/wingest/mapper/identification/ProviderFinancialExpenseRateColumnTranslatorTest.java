package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.tax.FinancialExpenseRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderFinancialExpenseRateColumnTranslator (apply path + read path)")
class ProviderFinancialExpenseRateColumnTranslatorTest {

    @Test
    @DisplayName("FinancialExpenseRate(15.00) projects to tangasfin = BigDecimal(15.00)")
    void financialExpenseRate_15_projects_to_tangasfin_15() {
        FinancialExpenseRate fer = FinancialExpenseRate.of(new BigDecimal("15.00"));

        assertThat(ProviderFinancialExpenseRateColumnTranslator.toColumn(fer))
                .isEqualByComparingTo(new BigDecimal("15.00"));
    }

    @Test
    @DisplayName("null FinancialExpenseRate projects to null tangasfin (no coercion to ZERO)")
    void null_financialExpenseRate_projects_to_null_tangasfin() {
        assertThat(ProviderFinancialExpenseRateColumnTranslator.toColumn(null))
                .as("A null FinancialExpenseRate must NOT be coerced to ZERO — the DDL default handles the column")
                .isNull();
    }

    @Test
    @DisplayName("tangasfin null collapses to null FinancialExpenseRate (DDL DEFAULT)")
    void tangasfin_null_collapses_to_null_financialExpenseRate() {
        assertThat(ProviderFinancialExpenseRateColumnTranslator.toDomain(null)).isNull();
    }

    @Test
    @DisplayName("tangasfin BigDecimal.ZERO (DDL default) collapses to null (the signum() == 0 collapse)")
    void tangasfin_zero_collapses_to_null_financialExpenseRate() {
        assertThat(ProviderFinancialExpenseRateColumnTranslator.toDomain(BigDecimal.ZERO))
                .as("DDL default ZERO must NOT create a FinancialExpenseRate(0) — collapse to null instead")
                .isNull();
    }

    @ParameterizedTest(name = "tangasfin {0} round-trips to FinancialExpenseRate({0})")
    @CsvSource({
            "0.01",
            "3.50",
            "15.00",
            "100.00"
    })
    @DisplayName("Valid tangasfin in (0, 100] round-trips into a FinancialExpenseRate VO")
    void tangasfin_valid_round_trips_to_financialExpenseRate(String value) {
        BigDecimal tangasfin = new BigDecimal(value);

        FinancialExpenseRate fer = ProviderFinancialExpenseRateColumnTranslator.toDomain(tangasfin);

        assertThat(fer)
                .as("Any value strictly greater than ZERO and within [0, 100] must produce a VO")
                .isNotNull();
        assertThat(fer.value()).isEqualByComparingTo(tangasfin);
    }

    @Test
    @DisplayName("tangasfin 150.00 (out of range, > 100) collapses to null — no corrupt VO escapes the read path")
    void tangasfin_above_max_collapses_to_null_financialExpenseRate() {
        assertThat(ProviderFinancialExpenseRateColumnTranslator.toDomain(new BigDecimal("150.00"))).isNull();
    }

    @Test
    @DisplayName("tangasfin -1.00 (negative, out of range) collapses to null — no corrupt VO escapes the read path")
    void tangasfin_negative_collapses_to_null_financialExpenseRate() {
        assertThat(ProviderFinancialExpenseRateColumnTranslator.toDomain(new BigDecimal("-1.00"))).isNull();
    }

    @Test
    @DisplayName("FinancialExpenseRate(15.00) round-trips through tangasfin (write path then read path)")
    void financialExpenseRate_15_round_trips_through_tangasfin() {
        FinancialExpenseRate original = FinancialExpenseRate.of(new BigDecimal("15.00"));
        BigDecimal tangasfin = ProviderFinancialExpenseRateColumnTranslator.toColumn(original);

        FinancialExpenseRate back = ProviderFinancialExpenseRateColumnTranslator.toDomain(tangasfin);

        assertThat(back).isNotNull();
        assertThat(back.value()).isEqualByComparingTo(tangasfin);
    }
}