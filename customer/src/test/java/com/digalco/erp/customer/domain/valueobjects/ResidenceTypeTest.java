package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.address.ResidenceType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ResidenceType enum")
class ResidenceTypeTest {

    @Test
    @DisplayName("declares exactly four values: SPAIN, EU, NON_EU, CANARY_ISLANDS")
    void declaresFourValues() {
        assertThat(ResidenceType.values())
                .containsExactly(
                        ResidenceType.SPAIN,
                        ResidenceType.EU,
                        ResidenceType.NON_EU,
                        ResidenceType.CANARY_ISLANDS);
    }

}
