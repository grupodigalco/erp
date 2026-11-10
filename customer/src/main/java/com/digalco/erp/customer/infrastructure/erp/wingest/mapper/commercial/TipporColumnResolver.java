package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;

public final class TipporColumnResolver {

    private TipporColumnResolver() {
    }

    public static String toColumn(TransportType transportType, ShippingServiceName shippingService) {
        String service = shippingService != null ? shippingService.value() : null;
        if (TipporColumnLabels.RECOGERAN.equals(service)) {
            return TipporColumnLabels.RECOGERAN;
        }
        if (TipporColumnLabels.RECOGEN_AGENCIA.equals(service)) {
            return TipporColumnLabels.RECOGEN_AGENCIA;
        }
        return transportType == TransportType.DUE
                ? TipporColumnLabels.PORTES_DEBIDOS
                : TipporColumnLabels.PORTES_PAGADOS;
    }
}
