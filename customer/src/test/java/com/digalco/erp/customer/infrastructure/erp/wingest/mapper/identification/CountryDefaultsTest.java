package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.identification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CountryDefaults (Wingest adapter-internal country literals)")
class CountryDefaultsTest {

    @Test
    @DisplayName("SPAIN_CODE constant pins the Spain alpha-2 ISO 3166-1 code")
    void spainCode_constant_is_ES() {
        assertThat(CountryDefaults.SPAIN_CODE).isEqualTo("ES");
    }
}