package com.digalco.erp.provider.domain.valueobjects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderType enum")
class ProviderTypeTest {

    @Test
    @DisplayName("declares exactly three values: PROVIDER, CREDITOR, CARRIER")
    void declaresThreeValues() {
        assertThat(ProviderType.values()).containsExactly(
                ProviderType.PROVIDER,
                ProviderType.CREDITOR,
                ProviderType.CARRIER);
    }
}