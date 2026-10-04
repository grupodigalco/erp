package com.digalco.erp.customer.infrastructure.external.wingest.mapper.identification;

import com.digalco.erp.shared.domain.valueobjects.WithholdingRate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WithholdingRateColumnTranslator (read path)")
class WithholdingRateColumnTranslatorTest {

    @ParameterizedTest(name = "tanirpf {0} round-trips to WithholdingRate({0})")
    @CsvSource({
            "15.00",
            "19.50",
            "100.00",
            "0.01"
    })
    @DisplayName("Valid tanirpf in (0, 100] round-trips into a WithholdingRate VO")
    void tanirpf_valid_round_trips_to_withholdingRate(String value) {
        BigDecimal tanirpf = new BigDecimal(value);

        WithholdingRate wr = WithholdingRateColumnTranslator.toDomain(tanirpf);

        assertThat(wr)
                .as("Any value strictly greater than ZERO and within [0, 100] must produce a VO")
                .isNotNull();
        assertThat(wr.value()).isEqualByComparingTo(tanirpf);
    }

    @Test
    @DisplayName("tanirpf = BigDecimal.ZERO (DDL default) collapses to null (no withholding assigned)")
    void tanirpf_zero_collapses_to_null_withholdings() {
        assertThat(WithholdingRateColumnTranslator.toDomain(BigDecimal.ZERO)).isNull();
    }

    @Test
    @DisplayName("tanirpf null collapses to null (defensive)")
    void tanirpf_null_collapses_to_null_withholdings() {
        assertThat(WithholdingRateColumnTranslator.toDomain(null)).isNull();
    }

    @Test
    @DisplayName("tanirpf 150.00 (out of range, > 100) collapses to null — no corrupt VO escapes the read path")
    void tanirpf_above_max_collapses_to_null_withholdings() {
        assertThat(WithholdingRateColumnTranslator.toDomain(new BigDecimal("150.00"))).isNull();
    }

    @Test
    @DisplayName("tanirpf -1.00 (negative, out of range) collapses to null — no corrupt VO escapes the read path")
    void tanirpf_negative_collapses_to_null_withholdings() {
        assertThat(WithholdingRateColumnTranslator.toDomain(new BigDecimal("-1.00"))).isNull();
    }

    @Test
    @DisplayName("WithholdingRate(15.00) round-trips through tanirpf (write path is outside this translator)")
    void withholdingRate_15_round_trips_through_tanirpf() {
        WithholdingRate original = WithholdingRate.of(new BigDecimal("15.00"));
        BigDecimal tanirpf = original.value();

        WithholdingRate back = WithholdingRateColumnTranslator.toDomain(tanirpf);

        assertThat(back).isNotNull();
        assertThat(back.value()).isEqualByComparingTo(tanirpf);
    }
}