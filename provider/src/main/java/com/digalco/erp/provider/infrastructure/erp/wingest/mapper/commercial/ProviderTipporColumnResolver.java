package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.TipporColumnLabels;

// Resolves the TIPPOR column value of a provider write. The provider has no
// transport-type override matrix: the shipping service is written verbatim and,
// when it is absent or blank, the column falls back to the 'Portes Pagados'
// label so it is never null nor empty.
public final class ProviderTipporColumnResolver {

    private ProviderTipporColumnResolver() {
    }

    public static String toColumn(ShippingServiceName shippingService) {
        String service = shippingService == null ? null : shippingService.value();
        if (service == null || service.isBlank()) {
            return TipporColumnLabels.PORTES_PAGADOS;
        }
        return service;
    }
}
