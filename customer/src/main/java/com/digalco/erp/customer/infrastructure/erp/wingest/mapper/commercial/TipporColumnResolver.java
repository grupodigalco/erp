package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

public final class TipporColumnResolver {

    private static final String RECOGERAN = "Recogerán";
    private static final String RECOGEN_AGENCIA = "Recogen en Agencia";
    private static final String PORTES_DEBIDOS = "Portes Debidos";
    private static final String PORTES_PAGADOS = "Portes Pagados";

    private TipporColumnResolver() {
    }

    public static String resolve(TransportType transportType, ShippingServiceName shippingService) {
        String service = shippingService != null ? shippingService.value() : null;
        if (RECOGERAN.equals(service)) {
            return RECOGERAN;
        }
        if (RECOGEN_AGENCIA.equals(service)) {
            return RECOGEN_AGENCIA;
        }
        return transportType == TransportType.DUE ? PORTES_DEBIDOS : PORTES_PAGADOS;
    }
}