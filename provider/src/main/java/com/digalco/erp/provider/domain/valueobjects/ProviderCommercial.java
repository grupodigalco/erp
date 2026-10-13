package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.Currency;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;

public record ProviderCommercial(
        BillingType billingType,
        ProviderType providerType,
        IsoStatus isoStatus,
        AgentName agent,
        TransportType transportType,
        ShippingServiceName shippingService,
        Currency currency) {

    public ProviderCommercial {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static ProviderCommercial create(
            BillingType billingType,
            ProviderType providerType,
            IsoStatus isoStatus,
            AgentName agent,
            TransportType transportType,
            ShippingServiceName shippingService,
            Currency currency) {
        return new ProviderCommercial(
                billingType, providerType, isoStatus, agent,
                transportType, shippingService, currency);
    }
}