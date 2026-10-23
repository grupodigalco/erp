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
    @DisplayName("'Recogerán' gana sobre transportType.DUE → 'Recogerán'")
    void shippingService_Recogeran_overrides_transportType_with_Recogeran() {
        String tippor = TipporColumnResolver.resolve(
                TransportType.DUE, ShippingServiceName.create("Recogerán"));

        assertThat(tippor)
                .as("Recogerán override must win regardless of transportType")
                .isEqualTo(RECOGERAN);
    }

    @Test
    @DisplayName("'Recogerán' gana sobre transportType.PAID → 'Recogerán' (override es absoluto)")
    void shippingService_Recogeran_overrides_transportType_PAID_with_Recogeran() {
        String tippor = TipporColumnResolver.resolve(
                TransportType.PAID, ShippingServiceName.create("Recogerán"));

        assertThat(tippor).isEqualTo(RECOGERAN);
    }

    @Test
    @DisplayName("'Recogen en Agencia' gana sobre transportType.PAID → 'Recogen en Agencia'")
    void shippingService_RecogenEnAgencia_overrides_transportType_with_RecogenEnAgencia() {
        String tippor = TipporColumnResolver.resolve(
                TransportType.PAID, ShippingServiceName.create("Recogen en Agencia"));

        assertThat(tippor)
                .as("Recogen en Agencia override must win regardless of transportType")
                .isEqualTo(RECOGEN_AGENCIA);
    }

    @Test
    @DisplayName("Servicio normal + transportType.PAID → 'Portes Pagados'")
    void shippingService_normal_with_transportType_PAID_projects_to_PortesPagados() {
        String tippor = TipporColumnResolver.resolve(
                TransportType.PAID, ShippingServiceName.create("Servicio Normal"));

        assertThat(tippor).isEqualTo(PORTES_PAGADOS);
    }

    @Test
    @DisplayName("Servicio normal + transportType.DUE → 'Portes Debidos'")
    void shippingService_normal_with_transportType_DUE_projects_to_PortesDebidos() {
        String tippor = TipporColumnResolver.resolve(
                TransportType.DUE, ShippingServiceName.create("Servicio Normal"));

        assertThat(tippor).isEqualTo(PORTES_DEBIDOS);
    }

    @Test
    @DisplayName("Shipping service null + transportType.PAID → 'Portes Pagados' (fallback defensivo)")
    void shippingService_null_with_transportType_PAID_falls_back_to_PortesPagados() {
        String tippor = TipporColumnResolver.resolve(TransportType.PAID, null);

        assertThat(tippor)
                .as("A null ShippingServiceName must collapse to the transportType-driven boilerplate — no NPE")
                .isEqualTo(PORTES_PAGADOS);
    }

    @Test
    @DisplayName("Shipping service null + transportType.DUE → 'Portes Debidos' (fallback defensivo)")
    void shippingService_null_with_transportType_DUE_falls_back_to_PortesDebidos() {
        String tippor = TipporColumnResolver.resolve(TransportType.DUE, null);

        assertThat(tippor).isEqualTo(PORTES_DEBIDOS);
    }
}
