package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ProviderTipporColumnResolver (TIPPOR write-path invariant)")
class ProviderTipporColumnResolverTest {

    @Test
    @DisplayName("an informed shipping service is written verbatim")
    void toColumn_writes_an_informed_shipping_service_verbatim() {
        String column = ProviderTipporColumnResolver.toColumn(
                ShippingServiceName.create("Recogerán"));

        assertThat(column)
                .as("an informed shipping service reaches the TIPPOR column verbatim — no matrix, no trimming")
                .isEqualTo("Recogerán");
    }

    @Test
    @DisplayName("an absent shipping service falls back to 'Portes Pagados'")
    void toColumn_falls_back_to_portes_pagados_when_the_shipping_service_is_absent() {
        String column = ProviderTipporColumnResolver.toColumn(null);

        assertThat(column)
                .as("an absent shipping service must never leave the TIPPOR column null or empty")
                .isEqualTo(TipporColumnLabels.PORTES_PAGADOS);
    }

    @Test
    @DisplayName("a blank shipping service falls back to 'Portes Pagados'")
    void toColumn_falls_back_to_portes_pagados_when_the_shipping_service_is_blank() {
        String column = ProviderTipporColumnResolver.toColumn(new ShippingServiceName("   "));

        assertThat(column)
                .as("a blank shipping service must never leave the TIPPOR column null or empty")
                .isEqualTo(TipporColumnLabels.PORTES_PAGADOS);
    }
}
