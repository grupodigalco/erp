package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TipporColumnResolver (shippingService override > transportType fallback)")
class TipporColumnResolverTest {

    private static final String RECOGERAN = TipporColumnLabels.RECOGERAN;
    private static final String RECOGEN_AGENCIA = TipporColumnLabels.RECOGEN_AGENCIA;
    private static final String PORTES_DEBIDOS = TipporColumnLabels.PORTES_DEBIDOS;
    private static final String PORTES_PAGADOS = TipporColumnLabels.PORTES_PAGADOS;

    @Test
    @DisplayName("'Recogerán' wins over transportType.DUE → 'Recogerán'")
    void shippingService_Pickup_overrides_transportType() {
        String tippor = TipporColumnResolver.toColumn(
                TransportType.DUE, ShippingServiceName.create("Recogerán"));

        assertThat(tippor)
                .as("Recogerán override must win regardless of transportType")
                .isEqualTo(RECOGERAN);
    }

    @Test
    @DisplayName("'Recogerán' wins over transportType.PAID → 'Recogerán' (the override is absolute)")
    void shippingService_Pickup_overrides_transportType_PAID() {
        String tippor = TipporColumnResolver.toColumn(
                TransportType.PAID, ShippingServiceName.create("Recogerán"));

        assertThat(tippor).isEqualTo(RECOGERAN);
    }

    @Test
    @DisplayName("'Recogen en Agencia' wins over transportType.PAID → 'Recogen en Agencia'")
    void shippingService_PickupAtAgency_overrides_transportType() {
        String tippor = TipporColumnResolver.toColumn(
                TransportType.PAID, ShippingServiceName.create("Recogen en Agencia"));

        assertThat(tippor)
                .as("Recogen en Agencia override must win regardless of transportType")
                .isEqualTo(RECOGEN_AGENCIA);
    }

    @Test
    @DisplayName("Normal service + transportType.PAID → 'Portes Pagados'")
    void shippingService_normal_with_transportType_PAID_projects_to_PostagePaid() {
        String tippor = TipporColumnResolver.toColumn(
                TransportType.PAID, ShippingServiceName.create("Servicio Normal"));

        assertThat(tippor).isEqualTo(PORTES_PAGADOS);
    }

    @Test
    @DisplayName("Normal service + transportType.DUE → 'Portes Debidos'")
    void shippingService_normal_with_transportType_DUE_projects_to_PostageDue() {
        String tippor = TipporColumnResolver.toColumn(
                TransportType.DUE, ShippingServiceName.create("Servicio Normal"));

        assertThat(tippor).isEqualTo(PORTES_DEBIDOS);
    }

    @Test
    @DisplayName("Shipping service null + transportType.PAID → 'Portes Pagados' (defensive fallback)")
    void shippingService_null_with_transportType_PAID_falls_back_to_PostagePaid() {
        String tippor = TipporColumnResolver.toColumn(TransportType.PAID, null);

        assertThat(tippor)
                .as("A null ShippingServiceName must collapse to the transportType-driven boilerplate — no NPE")
                .isEqualTo(PORTES_PAGADOS);
    }

    @Test
    @DisplayName("Shipping service null + transportType.DUE → 'Portes Debidos' (defensive fallback)")
    void shippingService_null_with_transportType_DUE_falls_back_to_PostageDue() {
        String tippor = TipporColumnResolver.toColumn(TransportType.DUE, null);

        assertThat(tippor).isEqualTo(PORTES_DEBIDOS);
    }
}
